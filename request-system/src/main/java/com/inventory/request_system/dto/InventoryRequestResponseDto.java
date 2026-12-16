package com.inventory.request_system.dto;

import java.time.Instant;

import com.inventory.request_system.model.InventoryItem;
import com.inventory.request_system.model.InventoryRequest;
import com.inventory.request_system.model.RequestStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryRequestResponseDto {
	private String id;
	private String staffId;
	private String staffName;
	private String staffEmail;
	private String itemId;
	private String itemName;
	private String itemCategory;
	private String itemUnit;
	private Integer currentAvailableQuantity;
	private Integer requestedQuantity;
	private RequestStatus status;
	private String purpose;
	private String adminRemarks;
	private String reviewedById;
	private String reviewedByName;
	private Instant createdAt;
	private Instant reviewedAt;

	public static InventoryRequestResponseDto from(InventoryRequest req) {
		return from(req, null);
	}

	public static InventoryRequestResponseDto from(InventoryRequest req, InventoryItem liveItem) {
		return InventoryRequestResponseDto.builder()
				.id(req.getId())
				.staffId(req.getStaffId())
				.staffName(req.getStaffName())
				.staffEmail(req.getStaffEmail())
				.itemId(req.getItemId())
				.itemName(liveItem != null ? liveItem.getName() : req.getItemName())
				.itemCategory(liveItem != null ? liveItem.getCategory() : req.getItemCategory())
				.itemUnit(liveItem != null ? liveItem.getUnit() : req.getItemUnit())
				.currentAvailableQuantity(liveItem != null ? liveItem.getAvailableQuantity() : null)
				.requestedQuantity(req.getRequestedQuantity())
				.status(req.getStatus())
				.purpose(req.getPurpose())
				.adminRemarks(req.getAdminRemarks())
				.reviewedById(req.getReviewedById())
				.reviewedByName(req.getReviewedByName())
				.createdAt(req.getCreatedAt())
				.reviewedAt(req.getReviewedAt())
				.build();
	}
}
