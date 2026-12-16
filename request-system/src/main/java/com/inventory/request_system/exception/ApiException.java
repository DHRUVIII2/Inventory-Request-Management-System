package com.inventory.request_system.exception;

import org.springframework.http.HttpStatus;

import lombok.Getter;

/**
 * Domain/API exception carrying an HTTP status code and user-facing message.
 */
@Getter
public class ApiException extends RuntimeException {

	private final HttpStatus status;

	public ApiException(HttpStatus status, String message) {
		super(message);
		this.status = status;
	}
}
