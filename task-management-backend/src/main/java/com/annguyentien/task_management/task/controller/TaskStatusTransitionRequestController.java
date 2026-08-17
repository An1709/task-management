package com.annguyentien.task_management.task.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.task.dto.request.CreateTaskStatusTransitionRequest;
import com.annguyentien.task_management.task.dto.request.ReviewTaskStatusTransitionRequest;
import com.annguyentien.task_management.task.dto.response.TaskStatusTransitionRequestResponse;
import com.annguyentien.task_management.task.service.TaskStatusTransitionRequestService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class TaskStatusTransitionRequestController {

	private final TaskStatusTransitionRequestService transitionRequestService;

	@PostMapping("/tasks/{task_id}/status-transition-requests")
	public ResponseEntity<ApiResponse<TaskStatusTransitionRequestResponse>> createRequest(
			@PathVariable("task_id") String taskId,
			@RequestBody CreateTaskStatusTransitionRequest request
	) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
				"Task status transition request created.",
				transitionRequestService.createRequest(taskId, request)
		));
	}

	@GetMapping("/tasks/{task_id}/status-transition-requests")
	public ResponseEntity<ApiResponse<List<TaskStatusTransitionRequestResponse>>> getRequests(
			@PathVariable("task_id") String taskId
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Task status transition requests returned.",
				transitionRequestService.getRequests(taskId)
		));
	}

	@PatchMapping("/task-status-transition-requests/{request_id}/approve")
	public ResponseEntity<ApiResponse<TaskStatusTransitionRequestResponse>> approveRequest(
			@PathVariable("request_id") String requestId
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Task status transition request approved.",
				transitionRequestService.approveRequest(requestId)
		));
	}

	@PatchMapping("/task-status-transition-requests/{request_id}/reject")
	public ResponseEntity<ApiResponse<TaskStatusTransitionRequestResponse>> rejectRequest(
			@PathVariable("request_id") String requestId,
			@RequestBody ReviewTaskStatusTransitionRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Task status transition request rejected.",
				transitionRequestService.rejectRequest(requestId, request)
		));
	}
}
