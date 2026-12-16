package com.inventory.request_system.config;

import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Normalizes MongoDB connection environment variables (MONGODB_URI, MONGO_URI, or a mongodb:// DATABASE_URL)
 * into {@code spring.data.mongodb.uri} for local .env and Render deployments.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {

	private static final String PROPERTY_SOURCE_NAME = "mongoUriNormalization";

	@Override
	public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
		String mongoUri = firstNonBlank(
				environment.getProperty("MONGODB_URI"),
				environment.getProperty("MONGO_URI"),
				environment.getProperty("SPRING_DATA_MONGODB_URI")
		);

		if (mongoUri == null) {
			String databaseUrl = environment.getProperty("DATABASE_URL");
			if (!isBlank(databaseUrl)
					&& (databaseUrl.startsWith("mongodb://") || databaseUrl.startsWith("mongodb+srv://"))) {
				mongoUri = databaseUrl.trim();
			}
		}

		if (mongoUri == null) {
			return;
		}

		Map<String, Object> overrides = new HashMap<>();
		overrides.put("spring.data.mongodb.uri", mongoUri);
		environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, overrides));
	}

	private String firstNonBlank(String... values) {
		for (String value : values) {
			if (!isBlank(value)) {
				return value.trim();
			}
		}
		return null;
	}

	private boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
