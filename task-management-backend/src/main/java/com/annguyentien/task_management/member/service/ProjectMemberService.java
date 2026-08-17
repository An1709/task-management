package com.annguyentien.task_management.member.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.AuthorizationErrorDetails;
import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.persistence.OffsetPageRequest;
import com.annguyentien.task_management.common.validation.CommonValidationCode;
import com.annguyentien.task_management.member.dto.request.AddProjectMemberRequest;
import com.annguyentien.task_management.member.dto.request.UpdateProjectMemberRoleRequest;
import com.annguyentien.task_management.member.dto.response.ProjectMemberPageResponse;
import com.annguyentien.task_management.member.dto.response.ProjectMemberResponse;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.error.MemberErrorCode;
import com.annguyentien.task_management.member.mapper.ProjectMemberMapper;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.member.validation.MemberValidationCode;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.project.error.ProjectErrorCode;
import com.annguyentien.task_management.project.service.ProjectAccessService;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.service.TaskAssigneeService;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.error.UserErrorCode;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.user.service.UserService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProjectMemberService {

	private static final int DEFAULT_MAX_RESULTS = 20;
	private static final int MAX_MAX_RESULTS = 100;

	private final ProjectAccessService projectAccessService;
	private final ProjectMemberRepository projectMemberRepository;
	private final UserRepository userRepository;
	private final UserService userService;
	private final ProjectMemberMapper projectMemberMapper;
	private final CurrentUserService currentUserService;
	private final TaskAssigneeService taskAssigneeService;

	@Transactional(readOnly = true)
	public ProjectMemberPageResponse getProjectMembers(String projectIdValue, String startAtValue, String maxResultsValue) {
		UUID projectId = parseId(projectIdValue, "project_id");
		int startAt = parsePagination(startAtValue, 0);
		int maxResults = parsePagination(maxResultsValue, DEFAULT_MAX_RESULTS);
		if (startAt < 0 || maxResults < 1 || maxResults > MAX_MAX_RESULTS) {
			throw new TaskManagementException("pagination", CommonValidationCode.INVALID_PAGINATION);
		}

		projectAccessService.findActiveProject(projectId);
		if (!projectMemberRepository.existsByProject_IdAndUser_Id(projectId, currentUserService.getCurrentUserId())) {
			throw projectNotFound();
		}

		Page<ProjectMember> memberPage = projectMemberRepository.findAllByProject_IdOrderByCreatedAtAsc(
				projectId,
				new OffsetPageRequest(
						startAt,
						maxResults,
						Sort.unsorted()
				)
		);
		List<ProjectMemberResponse> members = memberPage.stream()
				.map(projectMemberMapper::toResponse)
				.toList();
		boolean last = (long) startAt + members.size() >= memberPage.getTotalElements();
		return new ProjectMemberPageResponse(
				startAt,
				maxResults,
				memberPage.getTotalElements(),
				last,
				members
		);
	}

	@Transactional
	public ProjectMemberResponse addProjectMember(String projectIdValue, AddProjectMemberRequest request) {
		UUID projectId = parseId(projectIdValue, "project_id");
		Project project = requireOwner(projectId, "ADD_MEMBER");
		ProjectRole role = parseRole(request == null ? null : request.role());
		User targetUser = userService.findByEmail(request == null ? null : request.email())
				.orElseThrow(() -> new TaskManagementException(UserErrorCode.USER_NOT_FOUND));
		if (projectMemberRepository.existsByProject_IdAndUser_Id(projectId, targetUser.getId())) {
			throw new TaskManagementException(MemberErrorCode.MEMBER_ALREADY_EXISTS);
		}
		ProjectMember projectMember = projectMemberRepository.save(
				new ProjectMember(project, targetUser, role, findCurrentUser())
		);
		return projectMemberMapper.toResponse(projectMember);
	}

	@Transactional
	public ProjectMemberResponse updateProjectMemberRole(String projectIdValue, String userIdValue, UpdateProjectMemberRoleRequest request) {
		UUID projectId = parseId(projectIdValue, "project_id");
		UUID userId = parseId(userIdValue, "user_id");
		Project project = requireOwner(projectId, "CHANGE_MEMBER_ROLE");
		ProjectRole role = parseRole(request == null ? null : request.role());
		ProjectMember targetMember = findProjectMember(projectId, userId);
		if (targetMember.getRole() == ProjectRole.OWNER) {
			throw new TaskManagementException(ProjectErrorCode.OWNER_TRANSFER_REQUIRED);
		}
		targetMember.setRole(role);
		project.setUpdatedAt(Instant.now());
		return projectMemberMapper.toResponse(targetMember);
	}

	@Transactional
	public void removeProjectMember(String projectIdValue, String userIdValue) {
		UUID projectId = parseId(projectIdValue, "project_id");
		UUID userId = parseId(userIdValue, "user_id");
		Project project = requireOwner(projectId, "REMOVE_MEMBER");
		ProjectMember targetMember = findProjectMember(projectId, userId);
		if (targetMember.getRole() == ProjectRole.OWNER) {
			throw new TaskManagementException(ProjectErrorCode.OWNER_TRANSFER_REQUIRED);
		}
		taskAssigneeService.removeActiveAssignmentsForProjectMember(projectId, userId);
		projectMemberRepository.delete(targetMember);
		project.setUpdatedAt(Instant.now());
	}

	private Project requireOwner(UUID projectId, String action) {
		Project project = projectAccessService.findActiveProjectForUpdate(projectId);
		if (!projectMemberRepository.existsByProject_IdAndUser_Id(projectId, currentUserService.getCurrentUserId())) {
			throw projectNotFound();
		}
		return projectMemberRepository.findByProject_IdAndUser_IdAndRole(
						projectId,
						currentUserService.getCurrentUserId(),
						ProjectRole.OWNER
				)
				.map(member -> project)
				.orElseThrow(() -> forbidden("PROJECT", action));
	}

	private ProjectMember findProjectMember(UUID projectId, UUID userId) {
		return projectMemberRepository.findByProject_IdAndUser_Id(projectId, userId)
				.orElseThrow(() -> new TaskManagementException(MemberErrorCode.MEMBER_NOT_FOUND, new ResourceErrorDetails("PROJECT_MEMBER")));
	}

	private User findCurrentUser() {
		return userRepository.findById(currentUserService.getCurrentUserId())
				.orElseThrow(() -> new TaskManagementException(CommonErrorCode.UNAUTHORIZED));
	}

	private ProjectRole parseRole(String roleValue) {
		try {
			ProjectRole role = ProjectRole.valueOf(roleValue);
			if (role == ProjectRole.OWNER) {
				throw new TaskManagementException("role", MemberValidationCode.INVALID_PROJECT_ROLE);
			}
			return role;
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new TaskManagementException("role", MemberValidationCode.INVALID_PROJECT_ROLE);
		}
	}

	private UUID parseId(String idValue, String field) {
		try {
			return UUID.fromString(idValue);
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new TaskManagementException(field, CommonValidationCode.INVALID_ID_FORMAT);
		}
	}

	private int parsePagination(String value, int defaultValue) {
		if (value == null || value.isBlank()) {
			return defaultValue;
		}
		try {
			return Integer.parseInt(value);
		}
		catch (NumberFormatException exception) {
			throw new TaskManagementException("pagination", CommonValidationCode.INVALID_PAGINATION);
		}
	}

	private TaskManagementException forbidden(String resource, String action) {
		return new TaskManagementException(CommonErrorCode.FORBIDDEN, new AuthorizationErrorDetails(resource, action));
	}

	private TaskManagementException projectNotFound() {
		return new TaskManagementException(ProjectErrorCode.PROJECT_NOT_FOUND, new ResourceErrorDetails("PROJECT"));
	}
}
