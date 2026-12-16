package com.inventory.request_system.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InventoryRequestReviewDto {

	@Size(max = 500, message = "Remarks must be at most 500 characters")
	private String remarks;
}
