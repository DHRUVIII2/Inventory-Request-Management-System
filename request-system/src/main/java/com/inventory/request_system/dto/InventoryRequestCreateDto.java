package com.inventory.request_system.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InventoryRequestCreateDto {

	@NotBlank(message = "Inventory item ID is required")
	private String itemId;

	@NotNull(message = "Requested quantity is required")
	@Min(value = 1, message = "Requested quantity must be at least 1")
	private Integer requestedQuantity;

	@Size(max = 500, message = "Purpose must be at most 500 characters")
	private String purpose;
}
