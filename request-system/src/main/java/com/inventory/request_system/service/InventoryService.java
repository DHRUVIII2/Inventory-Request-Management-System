package com.inventory.request_system.service;

import java.time.Instant;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.inventory.request_system.dto.InventoryItemRequestDto;
import com.inventory.request_system.dto.InventoryItemResponseDto;
import com.inventory.request_system.exception.ApiException;
import com.inventory.request_system.model.InventoryItem;
import com.inventory.request_system.repository.InventoryItemRepository;
import com.inventory.request_system.repository.InventoryRequestRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class InventoryService {

	private final InventoryItemRepository inventoryItemRepository;
	private final InventoryRequestRepository inventoryRequestRepository;

	public List<InventoryItemResponseDto> getAllItems() {
		return inventoryItemRepository.findAllByOrderByNameAsc().stream()
				.map(InventoryItemResponseDto::from)
				.toList();
	}

	public InventoryItemResponseDto getItemById(String id) {
		InventoryItem item = inventoryItemRepository.findById(id)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inventory item not found"));
		return InventoryItemResponseDto.from(item);
	}

	public InventoryItemResponseDto createItem(InventoryItemRequestDto request) {
		String trimmedName = request.getName().trim();
		if (inventoryItemRepository.existsByNameIgnoreCase(trimmedName)) {
			throw new ApiException(HttpStatus.CONFLICT, "An inventory item with this name already exists");
		}

		Instant now = Instant.now();
		InventoryItem item = InventoryItem.builder()
				.name(trimmedName)
				.category(request.getCategory().trim())
				.description(request.getDescription() != null ? request.getDescription().trim() : null)
				.availableQuantity(request.getAvailableQuantity())
				.unit(normalizeUnit(request.getUnit()))
				.createdAt(now)
				.updatedAt(now)
				.build();

		try {
			return InventoryItemResponseDto.from(inventoryItemRepository.save(item));
		} catch (DuplicateKeyException ex) {
			throw new ApiException(HttpStatus.CONFLICT, "An inventory item with this name already exists");
		}
	}

	public InventoryItemResponseDto updateItem(String id, InventoryItemRequestDto request) {
		InventoryItem item = inventoryItemRepository.findById(id)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inventory item not found"));

		String trimmedName = request.getName().trim();
		if (inventoryItemRepository.existsByNameIgnoreCaseAndIdNot(trimmedName, id)) {
			throw new ApiException(HttpStatus.CONFLICT, "Another inventory item with this name already exists");
		}

		item.setName(trimmedName);
		item.setCategory(request.getCategory().trim());
		item.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
		item.setAvailableQuantity(request.getAvailableQuantity());
		item.setUnit(normalizeUnit(request.getUnit()));
		item.setUpdatedAt(Instant.now());

		try {
			return InventoryItemResponseDto.from(inventoryItemRepository.save(item));
		} catch (DuplicateKeyException ex) {
			throw new ApiException(HttpStatus.CONFLICT, "Another inventory item with this name already exists");
		}
	}

	public void deleteItem(String id) {
		InventoryItem item = inventoryItemRepository.findById(id)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Inventory item not found"));

		if (inventoryRequestRepository.existsByItemId(id)) {
			throw new ApiException(
					HttpStatus.CONFLICT,
					"Cannot delete an inventory item that has linked requests. Set its available quantity to 0 instead.");
		}

		inventoryItemRepository.delete(item);
	}

	private String normalizeUnit(String unit) {
		return (unit == null || unit.isBlank()) ? "pcs" : unit.trim();
	}
}
