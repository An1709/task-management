package com.annguyentien.task_management.project.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.project.dto.request.CreateProjectRequest;
import com.annguyentien.task_management.project.dto.request.TransferProjectOwnershipRequest;
import com.annguyentien.task_management.project.dto.request.UpdateProjectRequest;
import com.annguyentien.task_management.project.dto.response.ProjectPageResponse;
import com.annguyentien.task_management.project.dto.response.ProjectResponse;
import com.annguyentien.task_management.project.service.ProjectService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectController {

	private final ProjectService projectService;

	@PostMapping
	public ResponseEntity<ApiResponse<ProjectResponse>> createProject(@RequestBody CreateProjectRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("Project created.", projectService.createProject(request)));
	}

	@GetMapping
	public ResponseEntity<ApiResponse<ProjectPageResponse>> getProjects(
			@RequestParam(name = "keyword", required = false) String keyword,
			@RequestParam(name = "start_at", required = false) String startAt,
			@RequestParam(name = "max_results", required = false) String maxResults
	) {
		return ResponseEntity.ok(ApiResponse.success("Page returned.", projectService.getProjects(keyword, startAt, maxResults)));
	}

	@GetMapping("/{project_id}")
	public ResponseEntity<ApiResponse<ProjectResponse>> getProject(@PathVariable("project_id") String projectId) {
		return ResponseEntity.ok(ApiResponse.success("Project returned.", projectService.getProject(projectId)));
	}

	@PutMapping("/{project_id}")
	public ResponseEntity<ApiResponse<ProjectResponse>> updateProject(
			@PathVariable("project_id") String projectId,
			@RequestBody UpdateProjectRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success("Project updated.", projectService.updateProject(projectId, request)));
	}

	@PatchMapping("/{project_id}/owner")
	public ResponseEntity<ApiResponse<ProjectResponse>> transferProjectOwnership(
			@PathVariable("project_id") String projectId,
			@RequestBody TransferProjectOwnershipRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Project ownership transferred.",
				projectService.transferProjectOwnership(projectId, request)
		));
	}

	@DeleteMapping("/{project_id}")
	public ResponseEntity<ApiResponse<Void>> deleteProject(@PathVariable("project_id") String projectId) {
		projectService.deleteProject(projectId);
		return ResponseEntity.ok(ApiResponse.success("Project deleted.", null));
	}
}
