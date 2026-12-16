package com.inventory.request_system.service;

import java.time.Instant;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.inventory.request_system.dto.AuthResponseDto;
import com.inventory.request_system.dto.LoginRequestDto;
import com.inventory.request_system.dto.RegisterRequestDto;
import com.inventory.request_system.dto.UserSummaryDto;
import com.inventory.request_system.exception.ApiException;
import com.inventory.request_system.model.Role;
import com.inventory.request_system.model.User;
import com.inventory.request_system.repository.UserRepository;
import com.inventory.request_system.security.JwtService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

	private final UserRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final AuthenticationManager authenticationManager;

	public AuthResponseDto register(RegisterRequestDto request) {
		String email = request.getEmail().trim().toLowerCase();
		if (userRepository.existsByEmailIgnoreCase(email)) {
			throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
		}

		Role role = request.getRole() != null ? request.getRole() : Role.STAFF;
		User user = User.builder()
				.name(request.getName().trim())
				.email(email)
				.password(passwordEncoder.encode(request.getPassword()))
				.role(role)
				.createdAt(Instant.now())
				.build();

		try {
			User saved = userRepository.save(user);
			return buildAuthResponse(saved);
		} catch (DuplicateKeyException ex) {
			throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
		}
	}

	public AuthResponseDto login(LoginRequestDto request) {
		String email = request.getEmail().trim().toLowerCase();
		authenticationManager.authenticate(
				new UsernamePasswordAuthenticationToken(email, request.getPassword()));

		User user = userRepository.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

		return buildAuthResponse(user);
	}

	public UserSummaryDto getCurrentUser(String email) {
		User user = userRepository.findByEmailIgnoreCase(email)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
		return UserSummaryDto.from(user);
	}

	private AuthResponseDto buildAuthResponse(User user) {
		String token = jwtService.generateToken(user);
		return AuthResponseDto.builder()
				.token(token)
				.tokenType("Bearer")
				.expiresInMs(jwtService.getExpirationMs())
				.user(UserSummaryDto.from(user))
				.build();
	}
}
