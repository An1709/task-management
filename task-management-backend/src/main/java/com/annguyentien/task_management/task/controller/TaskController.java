package com.annguyentien.task_management.task.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.task.dto.request.CreateTaskRequest;
import com.annguyentien.task_management.task.dto.request.UpdateTaskRequest;
import com.annguyentien.task_management.task.dto.request.UpdateTaskAssigneesRequest;
import com.annguyentien.task_management.task.dto.request.UpdateTaskStatusRequest;
import com.annguyentien.task_management.task.dto.response.TaskPageResponse;
import com.annguyentien.task_management.task.dto.response.TaskResponse;
import com.annguyentien.task_management.task.dto.response.TaskWatcherResponse;
import com.annguyentien.task_management.task.service.TaskService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class TaskController {

	private final TaskService taskService;

	@PostMapping("/projects/{project_id}/tasks")
	public ResponseEntity<ApiResponse<TaskResponse>> createTask(
			@PathVariable("project_id") String projectId,
			@RequestBody CreateTaskRequest request
	) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("Task created.", taskService.createTask(projectId, request)));
	}

	@GetMapping("/projects/{project_id}/tasks")
	public ResponseEntity<ApiResponse<TaskPageResponse>> getTasks(
			@PathVariable("project_id") String projectId,
			@RequestParam(required = false) String keyword,
			@RequestParam(required = false) String title,
			@RequestParam(required = false) String status,
			@RequestParam(required = false) String priority,
			@RequestParam(name = "assignee_id", required = false) String assigneeId,
			@RequestParam(name = "start_at", required = false) String startAt,
			@RequestParam(name = "max_results", required = false) String maxResults
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Page returned.",
				taskService.getTasks(projectId, keyword, title, status, priority, assigneeId, startAt, maxResults)
		));
	}

	@GetMapping("/tasks/{task_id}")
	public ResponseEntity<ApiResponse<TaskResponse>> getTask(@PathVariable("task_id") String taskId) {
		return ResponseEntity.ok(ApiResponse.success("Task returned.", taskService.getTask(taskId)));
	}

	@PutMapping("/tasks/{task_id}")
	public ResponseEntity<ApiResponse<TaskResponse>> updateTask(
			@PathVariable("task_id") String taskId,
			@RequestBody UpdateTaskRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success("Task updated.", taskService.updateTask(taskId, request)));
	}

	@PatchMapping("/tasks/{task_id}/status")
	public ResponseEntity<ApiResponse<TaskResponse>> updateTaskStatus(
			@PathVariable("task_id") String taskId,
			@RequestBody UpdateTaskStatusRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Task status updated.",
				taskService.updateTaskStatus(taskId, request)
		));
	}

	@PatchMapping("/tasks/{task_id}/assignees")
	public ResponseEntity<ApiResponse<TaskResponse>> replaceTaskAssignees(
			@PathVariable("task_id") String taskId,
			@RequestBody UpdateTaskAssigneesRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Task assignees updated.",
				taskService.replaceTaskAssignees(taskId, request)
		));
	}

	@DeleteMapping("/tasks/{task_id}")
	public ResponseEntity<ApiResponse<Void>> deleteTask(@PathVariable("task_id") String taskId) {
		taskService.deleteTask(taskId);
		return ResponseEntity.ok(ApiResponse.success("Task deleted.", null));
	}

	@PostMapping("/tasks/{task_id}/watchers")
	public ResponseEntity<ApiResponse<TaskWatcherResponse>> watchTask(@PathVariable("task_id") String taskId) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("Task watcher added.", taskService.watchTask(taskId)));
	}

	@DeleteMapping("/tasks/{task_id}/watchers/me")
	public ResponseEntity<ApiResponse<Void>> unwatchTask(@PathVariable("task_id") String taskId) {
		taskService.unwatchTask(taskId);
		return ResponseEntity.ok(ApiResponse.success("Task watcher removed.", null));
	}
}
