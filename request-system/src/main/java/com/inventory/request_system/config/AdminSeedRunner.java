package com.inventory.request_system.config;

import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.inventory.request_system.model.Role;
import com.inventory.request_system.model.User;
import com.inventory.request_system.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Optionally provisions an initial ADMIN account when SEED_ADMIN_EMAIL and SEED_ADMIN_PASSWORD
 * environment variables are configured.
 */
@Component
@RequiredArgsConstructor
public class AdminSeedRunner implements CommandLineRunner {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	@Value("${app.seed.admin.name:System Admin}")
	private String adminName;

	@Value("${app.seed.admin.email:}")
	private String adminEmail;

	@Value("${app.seed.admin.password:}")
	private String adminPassword;

	@Override
	public void run(String... args) {
		if (adminEmail == null || adminEmail.isBlank() || adminPassword == null || adminPassword.isBlank()) {
			return;
		}
		String normalizedEmail = adminEmail.trim().toLowerCase();
		if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
			return;
		}

		User admin = User.builder()
				.name(adminName != null && !adminName.isBlank() ? adminName.trim() : "System Admin")
				.email(normalizedEmail)
				.password(passwordEncoder.encode(adminPassword))
				.role(Role.ADMIN)
				.createdAt(Instant.now())
				.build();
		userRepository.save(admin);
	}
}
