package com.inventory.request_system.dto;

import com.inventory.request_system.model.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequestDto {

	@NotBlank(message = "Name is required")
	@Size(max = 100, message = "Name must be at most 100 characters")
	private String name;

	@NotBlank(message = "Email is required")
	@Email(message = "Must be a valid email address")
	@Size(max = 150, message = "Email must be at most 150 characters")
	private String email;

	@NotBlank(message = "Password is required")
	@Size(min = 6, max = 100, message = "Password must be between 6 and 100 characters")
	private String password;

	/**
	 * Optional role (STAFF or ADMIN). Defaults to STAFF when omitted.
	 */
	private Role role = Role.STAFF;
}
