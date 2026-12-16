package com.inventory.request_system.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.inventory.request_system.model.InventoryItem;

public interface InventoryItemRepository extends MongoRepository<InventoryItem, String> {

	boolean existsByNameIgnoreCase(String name);

	boolean existsByNameIgnoreCaseAndIdNot(String name, String id);

	List<InventoryItem> findAllByOrderByNameAsc();
}
