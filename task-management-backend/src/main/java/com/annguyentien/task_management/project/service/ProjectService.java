package com.annguyentien.task_management.project.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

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
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.project.dto.request.CreateProjectRequest;
import com.annguyentien.task_management.project.dto.request.TransferProjectOwnershipRequest;
import com.annguyentien.task_management.project.dto.request.UpdateProjectRequest;
import com.annguyentien.task_management.project.dto.response.ProjectPageResponse;
import com.annguyentien.task_management.project.dto.response.ProjectResponse;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.project.error.ProjectErrorCode;
import com.annguyentien.task_management.project.mapper.ProjectMapper;
import com.annguyentien.task_management.project.repository.ProjectRepository;
import com.annguyentien.task_management.project.validation.ProjectValidationCode;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.service.TaskCascadeCleanupService;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.webhook.repository.WebhookSubscriptionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProjectService {

	private static final int DEFAULT_MAX_RESULTS = 20;
	private static final int MAX_MAX_RESULTS = 100;
	private static final int MAX_SEARCH_KEYWORD_LENGTH = 100;

	private final ProjectRepository projectRepository;
	private final ProjectAccessService projectAccessService;
	private final ProjectMemberRepository projectMemberRepository;
	private final UserRepository userRepository;
	private final ProjectMapper projectMapper;
	private final CurrentUserService currentUserService;
	private final TaskCascadeCleanupService taskCascadeCleanupService;
	private final WebhookSubscriptionRepository webhookSubscriptionRepository;

	@Transactional
	public ProjectResponse createProject(CreateProjectRequest request) {
		String name = validateName(request == null ? null : request.name());
		String description = validateDescription(request == null ? null : request.description());
		User currentUser = findCurrentUser();
		Project project = projectRepository.save(new Project(name, description, currentUser));
		projectMemberRepository.save(
				new ProjectMember(project, currentUser, ProjectRole.OWNER, null)
		);
		return toResponse(project);
	}

	@Transactional(readOnly = true)
	public ProjectPageResponse getProjects(String keywordValue, String startAtValue, String maxResultsValue) {
		int startAt = parsePagination(startAtValue, 0);
		int maxResults = parsePagination(maxResultsValue, DEFAULT_MAX_RESULTS);
		String keyword = validateKeyword(keywordValue);
		if (startAt < 0 || maxResults < 1 || maxResults > MAX_MAX_RESULTS) {
			throw new TaskManagementException("pagination", CommonValidationCode.INVALID_PAGINATION);
		}

		OffsetPageRequest pageRequest = new OffsetPageRequest(startAt, maxResults, Sort.unsorted());
		Page<ProjectMember> membershipPage = keyword == null
				? projectMemberRepository.findAllByUser_IdAndProject_DeletedAtIsNullOrderByProject_CreatedAtDesc(
						currentUserService.getCurrentUserId(),
						pageRequest
				)
				: projectMemberRepository.findAllByUserIdAndProjectKeyword(
						currentUserService.getCurrentUserId(),
						keyword,
						pageRequest
				);
		List<Project> projects = membershipPage.stream()
				.map(ProjectMember::getProject)
				.toList();
		Map<UUID, ProjectMember> ownersByProjectId = projects.isEmpty()
				? Map.of()
				: projectMemberRepository
						.findAllByProject_IdInAndRole(
								projects.stream().map(Project::getId).toList(),
								ProjectRole.OWNER
						)
						.stream()
						.collect(Collectors.toMap(
								member -> member.getProject().getId(),
								Function.identity()
						));
		List<ProjectResponse> accessibleProjects = projects.stream()
				.map(project -> toResponse(project, ownersByProjectId.get(project.getId())))
				.toList();
		boolean last = (long) startAt + accessibleProjects.size() >= membershipPage.getTotalElements();
		return new ProjectPageResponse(
				startAt,
				maxResults,
				membershipPage.getTotalElements(),
				last,
				accessibleProjects
		);
	}

	@Transactional(readOnly = true)
	public ProjectResponse getProject(String projectIdValue) {
		UUID projectId = parseProjectId(projectIdValue);
		Project project = projectAccessService.findActiveProject(projectId);
		if (!projectMemberRepository.existsByProject_IdAndUser_Id(projectId, currentUserService.getCurrentUserId())) {
			throw projectNotFound();
		}
		return toResponse(project);
	}

	@Transactional
	public ProjectResponse updateProject(String projectIdValue, UpdateProjectRequest request) {
		Project project = requireOwner(parseProjectId(projectIdValue), "UPDATE");
		project.setName(validateName(request == null ? null : request.name()));
		project.setDescription(validateDescription(request == null ? null : request.description()));
		return toResponse(project);
	}

	@Transactional
	public ProjectResponse transferProjectOwnership(String projectIdValue, TransferProjectOwnershipRequest request) {
		UUID projectId = parseProjectId(projectIdValue);
		UUID newOwnerId = parseNewOwnerId(request == null ? null : request.newOwnerId());
		UUID currentUserId = currentUserService.getCurrentUserId();

		Project project = projectAccessService.findActiveProjectForUpdate(projectId);
		ProjectMember currentOwner = projectMemberRepository.findByProject_IdAndUser_IdAndRole(
						projectId,
						currentUserId,
						ProjectRole.OWNER
				)
				.orElseThrow(() -> forbidden("PROJECT", "TRANSFER_OWNERSHIP"));

		if (currentUserId.equals(newOwnerId)) {
			throw new TaskManagementException("new_owner_id", ProjectValidationCode.OWNER_TRANSFER_TO_SELF_NOT_ALLOWED);
		}

		ProjectMember newOwner = projectMemberRepository.findByProject_IdAndUser_Id(projectId, newOwnerId)
				.orElseThrow(() -> new TaskManagementException(ProjectErrorCode.TARGET_NOT_PROJECT_MEMBER));
		if (newOwner.getRole() == ProjectRole.OWNER) {
			throw new TaskManagementException(ProjectErrorCode.CONCURRENT_MODIFICATION);
		}

		currentOwner.setRole(ProjectRole.EDITOR);
		projectMemberRepository.saveAndFlush(currentOwner);
		newOwner.setRole(ProjectRole.OWNER);
		projectMemberRepository.saveAndFlush(newOwner);
		project.setUpdatedAt(Instant.now());
		return toResponse(project);
	}

	@Transactional
	public void deleteProject(String projectIdValue) {
		Project project = projectAccessService.findActiveProjectForUpdate(parseProjectId(projectIdValue));
		if (!projectMemberRepository.existsByProject_IdAndUser_Id(project.getId(), currentUserService.getCurrentUserId())) {
			throw projectNotFound();
		}
		projectMemberRepository.findByProject_IdAndUser_IdAndRole(
						project.getId(), currentUserService.getCurrentUserId(), ProjectRole.OWNER)
				.orElseThrow(() -> forbidden("PROJECT", "DELETE"));
		Instant deletedAt = Instant.now();
		taskCascadeCleanupService.deleteProjectTasks(project, deletedAt);
		webhookSubscriptionRepository.disableAndSoftDeleteActiveByProjectId(project.getId(), deletedAt);
		project.setDeletedAt(deletedAt);
	}

	private Project requireOwner(UUID projectId, String action) {
		Project project = projectAccessService.findActiveProject(projectId);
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

	private ProjectResponse toResponse(Project project) {
		ProjectMember ownerMembership = projectMemberRepository
				.findByProject_IdAndRole(project.getId(), ProjectRole.OWNER)
				.orElseThrow(this::projectNotFound);
		return toResponse(project, ownerMembership);
	}

	private ProjectResponse toResponse(Project project, ProjectMember ownerMembership) {
		if (ownerMembership == null) {
			throw projectNotFound();
		}
		return projectMapper.toResponse(project, ownerMembership.getUser().getId());
	}

	private TaskManagementException forbidden(String resource, String action) {
		return new TaskManagementException(CommonErrorCode.FORBIDDEN, new AuthorizationErrorDetails(resource, action));
	}

	private TaskManagementException projectNotFound() {
		return new TaskManagementException(ProjectErrorCode.PROJECT_NOT_FOUND, new ResourceErrorDetails("PROJECT"));
	}

	private User findCurrentUser() {
		return userRepository.findById(currentUserService.getCurrentUserId())
				.orElseThrow(() -> new TaskManagementException(CommonErrorCode.UNAUTHORIZED));
	}

	private UUID parseProjectId(String projectIdValue) {
		try {
			return UUID.fromString(projectIdValue);
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new TaskManagementException("project_id", CommonValidationCode.INVALID_ID_FORMAT);
		}
	}

	private UUID parseNewOwnerId(String newOwnerIdValue) {
		if (newOwnerIdValue == null || newOwnerIdValue.isBlank()) {
			throw new TaskManagementException("new_owner_id", ProjectValidationCode.NEW_OWNER_ID_REQUIRED);
		}
		try {
			return UUID.fromString(newOwnerIdValue);
		}
		catch (IllegalArgumentException exception) {
			throw new TaskManagementException("new_owner_id", CommonValidationCode.INVALID_ID_FORMAT);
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

	private String validateKeyword(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		String normalizedKeyword = value.trim();
		if (normalizedKeyword.length() > MAX_SEARCH_KEYWORD_LENGTH
				|| normalizedKeyword.codePoints().anyMatch(Character::isISOControl)) {
			throw new TaskManagementException("keyword", ProjectValidationCode.INVALID_SEARCH_KEYWORD);
		}
		return normalizedKeyword;
	}

	private String validateName(String name) {
		String normalizedName = name == null ? null : name.trim();
		if (normalizedName == null || normalizedName.isEmpty() || normalizedName.length() > 150) {
			throw new TaskManagementException("name", ProjectValidationCode.PROJECT_NAME_REQUIRED);
		}
		return normalizedName;
	}

	private String validateDescription(String description) {
		if (description == null) {
			return null;
		}
		String normalizedDescription = description.trim();
		if (normalizedDescription.isEmpty()) {
			throw new TaskManagementException("description", ProjectValidationCode.PROJECT_DESCRIPTION_INVALID);
		}
		return normalizedDescription;
	}

}
