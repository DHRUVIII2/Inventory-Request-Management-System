package com.inventory.request_system.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InventoryItemRequestDto {

	@NotBlank(message = "Item name is required")
	@Size(max = 120, message = "Item name must be at most 120 characters")
	private String name;

	@NotBlank(message = "Category is required")
	@Size(max = 80, message = "Category must be at most 80 characters")
	private String category;

	@Size(max = 500, message = "Description must be at most 500 characters")
	private String description;

	@NotNull(message = "Available quantity is required")
	@Min(value = 0, message = "Available quantity cannot be negative")
	private Integer availableQuantity;

	@Size(max = 30, message = "Unit must be at most 30 characters")
	private String unit = "pcs";
}
