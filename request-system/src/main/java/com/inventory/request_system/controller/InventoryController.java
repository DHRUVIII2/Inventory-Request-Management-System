package com.inventory.request_system.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.inventory.request_system.dto.InventoryItemRequestDto;
import com.inventory.request_system.dto.InventoryItemResponseDto;
import com.inventory.request_system.service.InventoryService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {

	private final InventoryService inventoryService;

	@GetMapping
	public ResponseEntity<List<InventoryItemResponseDto>> getAllItems() {
		return ResponseEntity.ok(inventoryService.getAllItems());
	}

	@GetMapping("/{id}")
	public ResponseEntity<InventoryItemResponseDto> getItemById(@PathVariable String id) {
		return ResponseEntity.ok(inventoryService.getItemById(id));
	}

	@PostMapping
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<InventoryItemResponseDto> createItem(@Valid @RequestBody InventoryItemRequestDto request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.createItem(request));
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<InventoryItemResponseDto> updateItem(
			@PathVariable String id,
			@Valid @RequestBody InventoryItemRequestDto request) {
		return ResponseEntity.ok(inventoryService.updateItem(id, request));
	}

	@DeleteMapping("/{id}")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<Void> deleteItem(@PathVariable String id) {
		inventoryService.deleteItem(id);
		return ResponseEntity.noContent().build();
	}
}
