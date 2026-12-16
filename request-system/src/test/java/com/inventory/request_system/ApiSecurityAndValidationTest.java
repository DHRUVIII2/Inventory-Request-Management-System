package com.inventory.request_system;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.inventory.request_system.config.SecurityConfig;
import com.inventory.request_system.controller.AuthController;
import com.inventory.request_system.controller.HealthController;
import com.inventory.request_system.controller.InventoryController;
import com.inventory.request_system.controller.InventoryRequestController;
import com.inventory.request_system.dto.InventoryItemResponseDto;
import com.inventory.request_system.dto.InventoryRequestResponseDto;
import com.inventory.request_system.exception.GlobalExceptionHandler;
import com.inventory.request_system.model.RequestStatus;
import com.inventory.request_system.model.Role;
import com.inventory.request_system.model.User;
import com.inventory.request_system.security.CustomUserDetailsService;
import com.inventory.request_system.security.JwtAuthenticationFilter;
import com.inventory.request_system.security.JwtService;
import com.inventory.request_system.security.RestAccessDeniedHandler;
import com.inventory.request_system.security.RestAuthenticationEntryPoint;
import com.inventory.request_system.service.AuthService;
import com.inventory.request_system.service.InventoryRequestService;
import com.inventory.request_system.service.InventoryService;

@WebMvcTest(controllers = {
		AuthController.class,
		HealthController.class,
		InventoryController.class,
		InventoryRequestController.class
})
@Import({
		SecurityConfig.class,
		JwtService.class,
		JwtAuthenticationFilter.class,
		RestAuthenticationEntryPoint.class,
		RestAccessDeniedHandler.class,
		GlobalExceptionHandler.class
})
class ApiSecurityAndValidationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JwtService jwtService;

	@MockitoBean
	private CustomUserDetailsService customUserDetailsService;

	@MockitoBean
	private AuthService authService;

	@MockitoBean
	private InventoryService inventoryService;

	@MockitoBean
	private InventoryRequestService inventoryRequestService;

	@MockitoBean
	private MongoTemplate mongoTemplate;

	@Test
	void healthEndpoint_isPublic() throws Exception {
		mockMvc.perform(get("/api/health"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("UP"));
	}

	@Test
	void unauthenticatedInventoryRequest_returns401() throws Exception {
		mockMvc.perform(get("/api/inventory"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void staffUser_canViewInventoryAndSubmitRequest_butCannotCreateInventoryOrApproveRequests() throws Exception {
		String token = mockUserToken("staff-1", "Staff Member", "staff@example.com", Role.STAFF);
		when(inventoryService.getAllItems()).thenReturn(List.of(
				InventoryItemResponseDto.builder()
						.id("item-1")
						.name("HDMI Cable")
						.category("Accessories")
						.availableQuantity(12)
						.unit("pcs")
						.build()));
		when(inventoryRequestService.createRequest(any(), any())).thenReturn(
				InventoryRequestResponseDto.builder()
						.id("req-1")
						.itemId("item-1")
						.requestedQuantity(2)
						.status(RequestStatus.PENDING)
						.build());

		mockMvc.perform(get("/api/inventory")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value("HDMI Cable"));

		mockMvc.perform(post("/api/requests")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"itemId\":\"item-1\",\"requestedQuantity\":2,\"purpose\":\"Meeting room\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("PENDING"));

		mockMvc.perform(post("/api/inventory")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Monitor\",\"category\":\"Displays\",\"availableQuantity\":5,\"unit\":\"pcs\"}"))
				.andExpect(status().isForbidden());

		mockMvc.perform(post("/api/requests/req-1/approve")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());
	}

	@Test
	void adminUser_canCreateInventoryAndApproveRequests_butCannotSubmitStaffRequest() throws Exception {
		String token = mockUserToken("admin-1", "Admin User", "admin@example.com", Role.ADMIN);
		when(inventoryService.createItem(any())).thenReturn(
				InventoryItemResponseDto.builder()
						.id("item-2")
						.name("Ergonomic Chair")
						.category("Furniture")
						.availableQuantity(10)
						.unit("pcs")
						.build());
		when(inventoryRequestService.approveRequest("req-1", "admin@example.com", null)).thenReturn(
				InventoryRequestResponseDto.builder()
						.id("req-1")
						.status(RequestStatus.APPROVED)
						.build());

		mockMvc.perform(post("/api/inventory")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"name\":\"Ergonomic Chair\",\"category\":\"Furniture\",\"availableQuantity\":10,\"unit\":\"pcs\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.name").value("Ergonomic Chair"));

		mockMvc.perform(post("/api/requests/req-1/approve")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APPROVED"));

		mockMvc.perform(post("/api/requests")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"itemId\":\"item-2\",\"requestedQuantity\":1}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void staffRequestWithZeroQuantity_returns400ValidationError() throws Exception {
		String token = mockUserToken("staff-1", "Staff Member", "staff@example.com", Role.STAFF);

		mockMvc.perform(post("/api/requests")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"itemId\":\"item-1\",\"requestedQuantity\":0}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.fieldErrors.requestedQuantity").exists());
	}

	private String mockUserToken(String id, String name, String email, Role role) {
		User user = User.builder()
				.id(id)
				.name(name)
				.email(email)
				.password("encoded")
				.role(role)
				.build();

		UserDetails details = org.springframework.security.core.userdetails.User.builder()
				.username(email)
				.password("encoded")
				.authorities(List.of(new SimpleGrantedAuthority("ROLE_" + role.name())))
				.build();

		when(customUserDetailsService.loadUserByUsername(email)).thenReturn(details);
		return jwtService.generateToken(user);
	}
}
