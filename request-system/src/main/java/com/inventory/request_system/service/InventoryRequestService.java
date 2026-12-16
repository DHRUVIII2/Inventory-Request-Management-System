package com.inventory.request_system.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.inventory.request_system.dto.InventoryRequestCreateDto;
import com.inventory.request_system.dto.InventoryRequestResponseDto;
import com.inventory.request_system.exception.ApiException;
import com.inventory.request_system.model.InventoryItem;
import com.inventory.request_system.model.InventoryRequest;
import com.inventory.request_system.model.RequestStatus;
import com.inventory.request_system.model.Role;
import com.inventory.request_system.model.User;
import com.inventory.request_system.repository.InventoryItemRepository;
import com.inventory.request_system.repository.InventoryRequestRepository;
import com.inventory.request_system.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class InventoryRequestService {

	private final InventoryRequestRepository requestRepository;
	private final InventoryItemRepository itemRepository;
	private final UserRepository userRepository;
	private final MongoTemplate mongoTemplate;

	public InventoryRequestResponseDto createRequest(String staffEmail, InventoryRequestCreateDto dto) {
		User staff = findUserByEmail(staffEmail);
		if (staff.getRole() != Role.STAFF) {
			throw new ApiException(HttpStatus.FORBIDDEN, "Only STAFF members can submit inventory requests");
		}

		InventoryItem item = itemRepository.findById(dto.getItemId().trim())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inventory item not found"));

		// Critical business rule: requested quantity must not exceed available inventory stock
		if (dto.getRequestedQuantity() > item.getAvailableQuantity()) {
			throw new ApiException(
					HttpStatus.BAD_REQUEST,
					String.format(
							"Requested quantity (%d) exceeds available inventory stock (%d) for '%s'",
							dto.getRequestedQuantity(),
							item.getAvailableQuantity(),
							item.getName()));
		}

		InventoryRequest request = InventoryRequest.builder()
				.staffId(staff.getId())
				.staffName(staff.getName())
				.staffEmail(staff.getEmail())
				.itemId(item.getId())
				.itemName(item.getName())
				.itemCategory(item.getCategory())
				.itemUnit(item.getUnit())
				.requestedQuantity(dto.getRequestedQuantity())
				.status(RequestStatus.PENDING)
				.purpose(dto.getPurpose() != null && !dto.getPurpose().isBlank() ? dto.getPurpose().trim() : null)
				.createdAt(Instant.now())
				.build();

		InventoryRequest saved = requestRepository.save(request);
		return InventoryRequestResponseDto.from(saved, item);
	}

	public List<InventoryRequestResponseDto> getMyRequests(String staffEmail) {
		User staff = findUserByEmail(staffEmail);
		List<InventoryRequest> requests = requestRepository.findByStaffIdOrderByCreatedAtDesc(staff.getId());
		return mapWithLiveItems(requests);
	}

	public List<InventoryRequestResponseDto> getAllRequests(RequestStatus status) {
		List<InventoryRequest> requests = (status != null)
				? requestRepository.findByStatusOrderByCreatedAtDesc(status)
				: requestRepository.findAllByOrderByCreatedAtDesc();
		return mapWithLiveItems(requests);
	}

	public InventoryRequestResponseDto getRequestById(String requestId, String requesterEmail) {
		User requester = findUserByEmail(requesterEmail);
		InventoryRequest req = requestRepository.findById(requestId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inventory request not found"));

		if (requester.getRole() != Role.ADMIN && !req.getStaffId().equals(requester.getId())) {
			throw new ApiException(HttpStatus.FORBIDDEN, "You can only view your own inventory requests");
		}
		InventoryItem liveItem = itemRepository.findById(req.getItemId()).orElse(null);
		return InventoryRequestResponseDto.from(req, liveItem);
	}

	public InventoryRequestResponseDto approveRequest(String requestId, String adminEmail, String remarks) {
		User admin = findUserByEmail(adminEmail);
		if (admin.getRole() != Role.ADMIN) {
			throw new ApiException(HttpStatus.FORBIDDEN, "Only ADMIN users can approve inventory requests");
		}

		InventoryRequest req = requestRepository.findById(requestId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inventory request not found"));

		if (req.getStatus() != RequestStatus.PENDING) {
			throw new ApiException(
					HttpStatus.CONFLICT,
					"Only PENDING requests can be approved (current status: " + req.getStatus() + ")");
		}

		// Atomically decrement availableQuantity only if sufficient stock exists in MongoDB
		Query itemQuery = Query.query(
				Criteria.where("_id").is(req.getItemId())
						.and("availableQuantity").gte(req.getRequestedQuantity()));
		Update itemUpdate = new Update()
				.inc("availableQuantity", -req.getRequestedQuantity())
				.set("updatedAt", Instant.now());

		InventoryItem updatedItem = mongoTemplate.findAndModify(
				itemQuery,
				itemUpdate,
				FindAndModifyOptions.options().returnNew(true),
				InventoryItem.class);

		if (updatedItem == null) {
			InventoryItem existingItem = itemRepository.findById(req.getItemId())
					.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inventory item not found"));
			throw new ApiException(
					HttpStatus.CONFLICT,
					String.format(
							"Cannot approve request: requested quantity (%d) exceeds current available stock (%d) for '%s'",
							req.getRequestedQuantity(),
							existingItem.getAvailableQuantity(),
							existingItem.getName()));
		}

		// Atomically transition request status from PENDING -> APPROVED to prevent double-approval races
		Instant reviewedAt = Instant.now();
		String normalizedRemarks = (remarks != null && !remarks.isBlank()) ? remarks.trim() : null;
		Query requestQuery = Query.query(
				Criteria.where("_id").is(requestId)
						.and("status").is(RequestStatus.PENDING));
		Update requestUpdate = new Update()
				.set("status", RequestStatus.APPROVED)
				.set("adminRemarks", normalizedRemarks)
				.set("reviewedById", admin.getId())
				.set("reviewedByName", admin.getName())
				.set("reviewedAt", reviewedAt);

		InventoryRequest updatedRequest = mongoTemplate.findAndModify(
				requestQuery,
				requestUpdate,
				FindAndModifyOptions.options().returnNew(true),
				InventoryRequest.class);

		if (updatedRequest == null) {
			// Roll back atomic stock decrement if another admin reviewed the request concurrently
			mongoTemplate.updateFirst(
					Query.query(Criteria.where("_id").is(req.getItemId())),
					new Update().inc("availableQuantity", req.getRequestedQuantity()).set("updatedAt", Instant.now()),
					InventoryItem.class);
			throw new ApiException(HttpStatus.CONFLICT, "Only PENDING requests can be approved");
		}

		return InventoryRequestResponseDto.from(updatedRequest, updatedItem);
	}

	public InventoryRequestResponseDto rejectRequest(String requestId, String adminEmail, String remarks) {
		User admin = findUserByEmail(adminEmail);
		if (admin.getRole() != Role.ADMIN) {
			throw new ApiException(HttpStatus.FORBIDDEN, "Only ADMIN users can reject inventory requests");
		}

		InventoryRequest req = requestRepository.findById(requestId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inventory request not found"));

		if (req.getStatus() != RequestStatus.PENDING) {
			throw new ApiException(
					HttpStatus.CONFLICT,
					"Only PENDING requests can be rejected (current status: " + req.getStatus() + ")");
		}

		Instant reviewedAt = Instant.now();
		String normalizedRemarks = (remarks != null && !remarks.isBlank()) ? remarks.trim() : null;
		Query requestQuery = Query.query(
				Criteria.where("_id").is(requestId)
						.and("status").is(RequestStatus.PENDING));
		Update requestUpdate = new Update()
				.set("status", RequestStatus.REJECTED)
				.set("adminRemarks", normalizedRemarks)
				.set("reviewedById", admin.getId())
				.set("reviewedByName", admin.getName())
				.set("reviewedAt", reviewedAt);

		InventoryRequest updatedRequest = mongoTemplate.findAndModify(
				requestQuery,
				requestUpdate,
				FindAndModifyOptions.options().returnNew(true),
				InventoryRequest.class);

		if (updatedRequest == null) {
			throw new ApiException(HttpStatus.CONFLICT, "Only PENDING requests can be rejected");
		}

		InventoryItem liveItem = itemRepository.findById(updatedRequest.getItemId()).orElse(null);
		return InventoryRequestResponseDto.from(updatedRequest, liveItem);
	}

	private List<InventoryRequestResponseDto> mapWithLiveItems(List<InventoryRequest> requests) {
		Set<String> itemIds = requests.stream()
				.map(InventoryRequest::getItemId)
				.collect(Collectors.toSet());

		Map<String, InventoryItem> itemMap = itemRepository.findAllById(itemIds).stream()
				.collect(Collectors.toMap(InventoryItem::getId, Function.identity()));

		return requests.stream()
				.map(req -> InventoryRequestResponseDto.from(req, itemMap.get(req.getItemId())))
				.toList();
	}

	private User findUserByEmail(String email) {
		return userRepository.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
	}
}
