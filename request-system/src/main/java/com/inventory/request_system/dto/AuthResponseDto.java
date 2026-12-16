package com.inventory.request_system.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponseDto {
	private String token;
	private String tokenType;
	private long expiresInMs;
	private UserSummaryDto user;
}
