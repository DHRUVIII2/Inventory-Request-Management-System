package com.inventory.request_system.model;

import java.time.Instant;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Persistent inventory request document in MongoDB submitted by STAFF and reviewed by ADMIN.
 */
@Document(collection = "inventory_requests")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InventoryRequest {

	@Id
	private String id;

	@Indexed
	private String staffId;

	private String staffName;

	private String staffEmail;

	@Indexed
	private String itemId;

	private String itemName;

	private String itemCategory;

	private String itemUnit;

	private Integer requestedQuantity;

	@Indexed
	private RequestStatus status;

	private String purpose;

	private String adminRemarks;

	private String reviewedById;

	private String reviewedByName;

	@CreatedDate
	private Instant createdAt;

	private Instant reviewedAt;
}
