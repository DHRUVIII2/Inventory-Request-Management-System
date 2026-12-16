package com.inventory.request_system.dto;

import java.time.Instant;

import com.inventory.request_system.model.InventoryItem;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryItemResponseDto {
	private String id;
	private String name;
	private String category;
	private String description;
	private Integer availableQuantity;
	private String unit;
	private Instant createdAt;
	private Instant updatedAt;

	public static InventoryItemResponseDto from(InventoryItem item) {
		return InventoryItemResponseDto.builder()
				.id(item.getId())
				.name(item.getName())
				.category(item.getCategory())
				.description(item.getDescription())
				.availableQuantity(item.getAvailableQuantity())
				.unit(item.getUnit())
				.createdAt(item.getCreatedAt())
				.updatedAt(item.getUpdatedAt())
				.build();
	}
}
