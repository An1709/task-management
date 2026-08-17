package com.annguyentien.task_management.member.controller;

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

import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.member.dto.request.AddProjectMemberRequest;
import com.annguyentien.task_management.member.dto.request.UpdateProjectMemberRoleRequest;
import com.annguyentien.task_management.member.dto.response.ProjectMemberPageResponse;
import com.annguyentien.task_management.member.dto.response.ProjectMemberResponse;
import com.annguyentien.task_management.member.service.ProjectMemberService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/projects/{project_id}/members")
@RequiredArgsConstructor
public class ProjectMemberController {

	private final ProjectMemberService projectMemberService;

	@GetMapping
	public ResponseEntity<ApiResponse<ProjectMemberPageResponse>> getProjectMembers(
			@PathVariable("project_id") String projectId,
			@RequestParam(name = "start_at", required = false) String startAt,
			@RequestParam(name = "max_results", required = false) String maxResults
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Page returned.",
				projectMemberService.getProjectMembers(projectId, startAt, maxResults)
		));
	}

	@PostMapping
	public ResponseEntity<ApiResponse<ProjectMemberResponse>> addProjectMember(
			@PathVariable("project_id") String projectId,
			@RequestBody AddProjectMemberRequest request
	) {
		return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(
				"Project member added.",
				projectMemberService.addProjectMember(projectId, request)
		));
	}

	@PatchMapping("/{user_id}/role")
	public ResponseEntity<ApiResponse<ProjectMemberResponse>> updateProjectMemberRole(
			@PathVariable("project_id") String projectId,
			@PathVariable("user_id") String userId,
			@RequestBody UpdateProjectMemberRoleRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Member role updated.",
				projectMemberService.updateProjectMemberRole(projectId, userId, request)
		));
	}

	@DeleteMapping("/{user_id}")
	public ResponseEntity<ApiResponse<Void>> removeProjectMember(
			@PathVariable("project_id") String projectId,
			@PathVariable("user_id") String userId
	) {
		projectMemberService.removeProjectMember(projectId, userId);
		return ResponseEntity.ok(ApiResponse.success("Project member removed.", null));
	}
}
