package com.inventory.request_system.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.inventory.request_system.dto.InventoryRequestCreateDto;
import com.inventory.request_system.dto.InventoryRequestResponseDto;
import com.inventory.request_system.dto.InventoryRequestReviewDto;
import com.inventory.request_system.model.RequestStatus;
import com.inventory.request_system.service.InventoryRequestService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/requests")
@RequiredArgsConstructor
public class InventoryRequestController {

	private final InventoryRequestService inventoryRequestService;

	@PostMapping
	@PreAuthorize("hasRole('STAFF')")
	public ResponseEntity<InventoryRequestResponseDto> createRequest(
			Authentication authentication,
			@Valid @RequestBody InventoryRequestCreateDto request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(inventoryRequestService.createRequest(authentication.getName(), request));
	}

	@GetMapping("/my")
	@PreAuthorize("hasRole('STAFF')")
	public ResponseEntity<List<InventoryRequestResponseDto>> getMyRequests(Authentication authentication) {
		return ResponseEntity.ok(inventoryRequestService.getMyRequests(authentication.getName()));
	}

	@GetMapping
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<List<InventoryRequestResponseDto>> getAllRequests(
			@RequestParam(required = false) RequestStatus status) {
		return ResponseEntity.ok(inventoryRequestService.getAllRequests(status));
	}

	@GetMapping("/{id}")
	public ResponseEntity<InventoryRequestResponseDto> getRequestById(
			@PathVariable String id,
			Authentication authentication) {
		return ResponseEntity.ok(inventoryRequestService.getRequestById(id, authentication.getName()));
	}

	@PostMapping("/{id}/approve")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<InventoryRequestResponseDto> approveRequest(
			@PathVariable String id,
			Authentication authentication,
			@Valid @RequestBody(required = false) InventoryRequestReviewDto review) {
		String remarks = review != null ? review.getRemarks() : null;
		return ResponseEntity.ok(inventoryRequestService.approveRequest(id, authentication.getName(), remarks));
	}

	@PostMapping("/{id}/reject")
	@PreAuthorize("hasRole('ADMIN')")
	public ResponseEntity<InventoryRequestResponseDto> rejectRequest(
			@PathVariable String id,
			Authentication authentication,
			@Valid @RequestBody(required = false) InventoryRequestReviewDto review) {
		String remarks = review != null ? review.getRemarks() : null;
		return ResponseEntity.ok(inventoryRequestService.rejectRequest(id, authentication.getName(), remarks));
	}
}
