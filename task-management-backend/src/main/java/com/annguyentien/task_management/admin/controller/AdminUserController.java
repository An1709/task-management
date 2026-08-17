package com.annguyentien.task_management.admin.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.annguyentien.task_management.admin.dto.request.CreateAdminUserRequest;
import com.annguyentien.task_management.admin.dto.request.ResetUserPasswordRequest;
import com.annguyentien.task_management.admin.dto.request.UpdateAdminUserRequest;
import com.annguyentien.task_management.admin.dto.request.UpdateSystemRoleRequest;
import com.annguyentien.task_management.admin.dto.request.UpdateUserStatusRequest;
import com.annguyentien.task_management.admin.dto.response.AdminUserPageResponse;
import com.annguyentien.task_management.admin.dto.response.AdminUserResponse;
import com.annguyentien.task_management.admin.service.AdminUserService;
import com.annguyentien.task_management.common.response.ApiResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

	private final AdminUserService adminUserService;

	@GetMapping
	public ResponseEntity<ApiResponse<AdminUserPageResponse>> getUsers(
			@RequestParam(required = false) String search,
			@RequestParam(name = "is_active", required = false) String active,
			@RequestParam(name = "system_role", required = false) String systemRole,
			@RequestParam(name = "is_root_admin", required = false) String rootAdmin,
			@RequestParam(name = "start_at", required = false) String startAt,
			@RequestParam(name = "max_results", required = false) String maxResults,
			@RequestParam(name = "sort_by", required = false) String sortBy,
			@RequestParam(name = "sort_direction", required = false) String sortDirection
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"User accounts returned.",
				adminUserService.getUsers(
						search,
						active,
						systemRole,
						rootAdmin,
						startAt,
						maxResults,
						sortBy,
						sortDirection
				)
		));
	}

	@GetMapping("/{user_id}")
	public ResponseEntity<ApiResponse<AdminUserResponse>> getUser(@PathVariable("user_id") String userId) {
		return ResponseEntity.ok(ApiResponse.success("User account returned.", adminUserService.getUser(userId)));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<AdminUserResponse>> createUser(@RequestBody CreateAdminUserRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("User account created.", adminUserService.createUser(request)));
	}

	@PatchMapping("/{user_id}")
	public ResponseEntity<ApiResponse<AdminUserResponse>> updateUser(
			@PathVariable("user_id") String userId,
			@RequestBody UpdateAdminUserRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"User account updated.",
				adminUserService.updateUser(userId, request)
		));
	}

	@PatchMapping("/{user_id}/status")
	public ResponseEntity<ApiResponse<AdminUserResponse>> updateStatus(
			@PathVariable("user_id") String userId,
			@RequestBody UpdateUserStatusRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"User account status updated.",
				adminUserService.updateStatus(userId, request)
		));
	}

	@PatchMapping("/{user_id}/system-role")
	public ResponseEntity<ApiResponse<AdminUserResponse>> updateSystemRole(
			@PathVariable("user_id") String userId,
			@RequestBody UpdateSystemRoleRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"User system role updated.",
				adminUserService.updateSystemRole(userId, request)
		));
	}

	@PatchMapping("/{user_id}/password")
	public ResponseEntity<ApiResponse<Void>> resetPassword(
			@PathVariable("user_id") String userId,
			@RequestBody ResetUserPasswordRequest request
	) {
		adminUserService.resetPassword(userId, request);
		return ResponseEntity.ok(ApiResponse.success("User password reset.", null));
	}

	@DeleteMapping("/{user_id}")
	public ResponseEntity<ApiResponse<Void>> archiveUser(@PathVariable("user_id") String userId) {
		adminUserService.archiveUser(userId);
		return ResponseEntity.ok(ApiResponse.success("User account archived.", null));
	}
}
