package com.inventory.request_system.controller;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.bson.Document;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/health")
@RequiredArgsConstructor
public class HealthController {

	private final ObjectProvider<MongoTemplate> mongoTemplateProvider;

	@GetMapping
	public ResponseEntity<Map<String, Object>> health() {
		String dbStatus = "UNKNOWN";
		MongoTemplate mongoTemplate = mongoTemplateProvider.getIfAvailable();
		if (mongoTemplate != null) {
			try {
				mongoTemplate.executeCommand(new Document("ping", 1));
				dbStatus = "UP";
			} catch (Exception ex) {
				dbStatus = "DOWN";
			}
		}

		Map<String, Object> body = new LinkedHashMap<>();
		body.put("status", "UP");
		body.put("database", dbStatus);
		body.put("service", "inventory-request-system");
		body.put("timestamp", Instant.now().toString());
		return ResponseEntity.ok(body);
	}
}
