package com.inventory.request_system.dto;

import com.inventory.request_system.model.Role;
import com.inventory.request_system.model.User;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSummaryDto {
	private String id;
	private String name;
	private String email;
	private Role role;

	public static UserSummaryDto from(User user) {
		return UserSummaryDto.builder()
				.id(user.getId())
				.name(user.getName())
				.email(user.getEmail())
				.role(user.getRole())
				.build();
	}
}
