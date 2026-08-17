package com.annguyentien.task_management.user.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.user.dto.request.UpdateCurrentUserRequest;
import com.annguyentien.task_management.user.dto.response.UserResponse;
import com.annguyentien.task_management.user.service.UserService;

@RestController
@RequestMapping("/users")
public class UserController {

	private final UserService userService;

	public UserController(UserService userService) {
		this.userService = userService;
	}

	@GetMapping("/me")
	public ResponseEntity<ApiResponse<UserResponse>> getCurrentUser() {
		return ResponseEntity.ok(ApiResponse.success("Current user returned.", userService.getCurrentUserProfile()));
	}

	@PutMapping("/me")
	public ResponseEntity<ApiResponse<UserResponse>> updateCurrentUser(@RequestBody UpdateCurrentUserRequest request) {
		return ResponseEntity.ok(ApiResponse.success("Profile updated.", userService.updateCurrentUserProfile(request)));
	}
}
