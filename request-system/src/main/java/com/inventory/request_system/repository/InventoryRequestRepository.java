package com.inventory.request_system.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.inventory.request_system.model.InventoryRequest;
import com.inventory.request_system.model.RequestStatus;

public interface InventoryRequestRepository extends MongoRepository<InventoryRequest, String> {

	List<InventoryRequest> findByStaffIdOrderByCreatedAtDesc(String staffId);

	List<InventoryRequest> findAllByOrderByCreatedAtDesc();

	List<InventoryRequest> findByStatusOrderByCreatedAtDesc(RequestStatus status);

	boolean existsByItemId(String itemId);
}
