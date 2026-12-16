package com.inventory.request_system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpStatus;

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
import com.inventory.request_system.service.InventoryRequestService;

@ExtendWith(MockitoExtension.class)
class InventoryRequestServiceTest {

	@Mock
	private InventoryRequestRepository requestRepository;

	@Mock
	private InventoryItemRepository itemRepository;

	@Mock
	private UserRepository userRepository;

	@Mock
	private MongoTemplate mongoTemplate;

	@InjectMocks
	private InventoryRequestService service;

	private User staffUser;
	private User adminUser;
	private InventoryItem laptopItem;

	@BeforeEach
	void setUp() {
		staffUser = User.builder()
				.id("user-staff-1")
				.name("Alice Staff")
				.email("alice@example.com")
				.role(Role.STAFF)
				.build();

		adminUser = User.builder()
				.id("user-admin-1")
				.name("Bob Admin")
				.email("admin@example.com")
				.role(Role.ADMIN)
				.build();

		laptopItem = InventoryItem.builder()
				.id("item-1")
				.name("Dell Latitude 5440")
				.category("Laptops")
				.availableQuantity(5)
				.unit("pcs")
				.build();
	}

	@Test
	void createRequest_rejectsWhenRequestedQuantityExceedsAvailableStock() {
		InventoryRequestCreateDto dto = new InventoryRequestCreateDto();
		dto.setItemId("item-1");
		dto.setRequestedQuantity(8);
		dto.setPurpose("New hires onboarding");

		when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(staffUser));
		when(itemRepository.findById("item-1")).thenReturn(Optional.of(laptopItem));

		assertThatThrownBy(() -> service.createRequest("alice@example.com", dto))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> {
					ApiException apiEx = (ApiException) ex;
					assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
					assertThat(apiEx.getMessage()).contains("exceeds available inventory stock");
				});

		verify(requestRepository, never()).save(any());
	}

	@Test
	void createRequest_savesPendingRequestWhenWithinAvailableStock() {
		InventoryRequestCreateDto dto = new InventoryRequestCreateDto();
		dto.setItemId("item-1");
		dto.setRequestedQuantity(3);
		dto.setPurpose("QA lab setup");

		when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(staffUser));
		when(itemRepository.findById("item-1")).thenReturn(Optional.of(laptopItem));
		when(requestRepository.save(any(InventoryRequest.class))).thenAnswer(inv -> {
			InventoryRequest req = inv.getArgument(0);
			req.setId("req-1");
			return req;
		});

		InventoryRequestResponseDto result = service.createRequest("alice@example.com", dto);

		assertThat(result.getId()).isEqualTo("req-1");
		assertThat(result.getStatus()).isEqualTo(RequestStatus.PENDING);
		assertThat(result.getRequestedQuantity()).isEqualTo(3);
		assertThat(result.getCurrentAvailableQuantity()).isEqualTo(5);
	}

	@Test
	void approveRequest_atomicallyDecrementsStockAndMarksApproved() {
		InventoryRequest pending = InventoryRequest.builder()
				.id("req-1")
				.staffId(staffUser.getId())
				.staffName(staffUser.getName())
				.staffEmail(staffUser.getEmail())
				.itemId(laptopItem.getId())
				.itemName(laptopItem.getName())
				.itemCategory(laptopItem.getCategory())
				.itemUnit(laptopItem.getUnit())
				.requestedQuantity(2)
				.status(RequestStatus.PENDING)
				.createdAt(Instant.now())
				.build();

		InventoryItem updatedItem = InventoryItem.builder()
				.id(laptopItem.getId())
				.name(laptopItem.getName())
				.category(laptopItem.getCategory())
				.availableQuantity(3)
				.unit("pcs")
				.build();

		InventoryRequest approvedReq = InventoryRequest.builder()
				.id("req-1")
				.staffId(staffUser.getId())
				.staffName(staffUser.getName())
				.staffEmail(staffUser.getEmail())
				.itemId(laptopItem.getId())
				.itemName(laptopItem.getName())
				.itemCategory(laptopItem.getCategory())
				.itemUnit(laptopItem.getUnit())
				.requestedQuantity(2)
				.status(RequestStatus.APPROVED)
				.reviewedById(adminUser.getId())
				.reviewedByName(adminUser.getName())
				.adminRemarks("Approved for QA")
				.createdAt(pending.getCreatedAt())
				.reviewedAt(Instant.now())
				.build();

		when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(adminUser));
		when(requestRepository.findById("req-1")).thenReturn(Optional.of(pending));
		when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(InventoryItem.class)))
				.thenReturn(updatedItem);
		when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(InventoryRequest.class)))
				.thenReturn(approvedReq);

		InventoryRequestResponseDto response = service.approveRequest("req-1", "admin@example.com", "Approved for QA");

		assertThat(response.getStatus()).isEqualTo(RequestStatus.APPROVED);
		assertThat(response.getCurrentAvailableQuantity()).isEqualTo(3);
		assertThat(response.getReviewedByName()).isEqualTo("Bob Admin");
	}

	@Test
	void approveRequest_rejectsWithConflictWhenLiveStockIsInsufficient() {
		InventoryRequest pending = InventoryRequest.builder()
				.id("req-1")
				.staffId(staffUser.getId())
				.itemId(laptopItem.getId())
				.requestedQuantity(10)
				.status(RequestStatus.PENDING)
				.build();

		when(userRepository.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(adminUser));
		when(requestRepository.findById("req-1")).thenReturn(Optional.of(pending));
		when(mongoTemplate.findAndModify(any(Query.class), any(Update.class), any(FindAndModifyOptions.class), eq(InventoryItem.class)))
				.thenReturn(null);
		when(itemRepository.findById("item-1")).thenReturn(Optional.of(laptopItem));

		assertThatThrownBy(() -> service.approveRequest("req-1", "admin@example.com", null))
				.isInstanceOf(ApiException.class)
				.satisfies(ex -> {
					ApiException apiEx = (ApiException) ex;
					assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.CONFLICT);
					assertThat(apiEx.getMessage()).contains("exceeds current available stock");
				});
	}

	@Test
	void getMyRequests_returnsLiveItemQuantities() {
		InventoryRequest req = InventoryRequest.builder()
				.id("req-1")
				.staffId(staffUser.getId())
				.itemId("item-1")
				.requestedQuantity(2)
				.status(RequestStatus.PENDING)
				.build();

		when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(staffUser));
		when(requestRepository.findByStaffIdOrderByCreatedAtDesc("user-staff-1")).thenReturn(List.of(req));
		when(itemRepository.findAllById(any())).thenReturn(List.of(laptopItem));

		List<InventoryRequestResponseDto> results = service.getMyRequests("alice@example.com");

		assertThat(results).hasSize(1);
		assertThat(results.get(0).getCurrentAvailableQuantity()).isEqualTo(5);
	}
}
