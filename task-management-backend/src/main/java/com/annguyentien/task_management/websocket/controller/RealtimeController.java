package com.annguyentien.task_management.websocket.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.websocket.dto.response.RealtimePermissionResponse;
import com.annguyentien.task_management.websocket.service.RealtimeService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class RealtimeController {

	private final RealtimeService realtimeService;

	@GetMapping("/{project_id}/realtime/permission")
	public ResponseEntity<ApiResponse<RealtimePermissionResponse>> getRealtimePermission(
			@PathVariable("project_id") String projectId
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Realtime permission returned.",
				realtimeService.getPermission(projectId)
		));
	}
}
