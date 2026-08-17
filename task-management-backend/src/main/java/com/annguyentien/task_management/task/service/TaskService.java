package com.annguyentien.task_management.task.service;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.AuthorizationErrorDetails;
import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.exception.TaskStatusTransitionDetails;
import com.annguyentien.task_management.common.exception.TaskVersionConflictDetails;
import com.annguyentien.task_management.common.persistence.OffsetPageRequest;
import com.annguyentien.task_management.common.validation.CommonValidationCode;
import com.annguyentien.task_management.member.entity.ProjectMember;
import com.annguyentien.task_management.member.entity.ProjectRole;
import com.annguyentien.task_management.member.repository.ProjectMemberRepository;
import com.annguyentien.task_management.notification.service.NotificationService;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.project.error.ProjectErrorCode;
import com.annguyentien.task_management.project.service.ProjectAccessService;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.dto.request.CreateTaskRequest;
import com.annguyentien.task_management.task.dto.request.UpdateTaskRequest;
import com.annguyentien.task_management.task.dto.request.UpdateTaskAssigneesRequest;
import com.annguyentien.task_management.task.dto.request.UpdateTaskStatusRequest;
import com.annguyentien.task_management.task.dto.response.TaskAssigneeResponse;
import com.annguyentien.task_management.task.dto.response.TaskPageResponse;
import com.annguyentien.task_management.task.dto.response.TaskResponse;
import com.annguyentien.task_management.task.dto.response.TaskWatcherResponse;
import com.annguyentien.task_management.task.entity.Task;
import com.annguyentien.task_management.task.entity.TaskAssignee;
import com.annguyentien.task_management.task.entity.TaskPriority;
import com.annguyentien.task_management.task.entity.TaskStatus;
import com.annguyentien.task_management.task.entity.TaskWatcher;
import com.annguyentien.task_management.task.error.TaskErrorCode;
import com.annguyentien.task_management.task.mapper.TaskMapper;
import com.annguyentien.task_management.task.repository.TaskRepository;
import com.annguyentien.task_management.task.repository.TaskAssigneeRepository;
import com.annguyentien.task_management.task.repository.TaskWatcherRepository;
import com.annguyentien.task_management.task.validation.TaskValidationCode;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.webhook.service.WebhookService;

import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TaskService {

	private static final int DEFAULT_MAX_RESULTS = 20;
	private static final int MAX_MAX_RESULTS = 100;

	private final TaskRepository taskRepository;
	private final TaskAssigneeRepository taskAssigneeRepository;
	private final TaskWatcherRepository taskWatcherRepository;
	private final ProjectAccessService projectAccessService;
	private final ProjectMemberRepository projectMemberRepository;
	private final UserRepository userRepository;
	private final TaskMapper taskMapper;
	private final TaskStateMachine taskStateMachine;
	private final TaskAuthorizationService taskAuthorizationService;
	private final NotificationService notificationService;
	private final CurrentUserService currentUserService;
	private WebhookService webhookService;
	private TaskCascadeCleanupService taskCascadeCleanupService;

	@Autowired
	void setWebhookService(WebhookService webhookService) {
		this.webhookService = webhookService;
	}

	@Autowired
	void setTaskCascadeCleanupService(TaskCascadeCleanupService taskCascadeCleanupService) {
		this.taskCascadeCleanupService = taskCascadeCleanupService;
	}

	@Transactional
	public TaskResponse createTask(String projectIdValue, CreateTaskRequest request) {
		UUID projectId = parseId(projectIdValue, "project_id");
		Project project = projectAccessService.findActiveProject(projectId);
		requireEditor(projectId, "CREATE");
		validateDueDate(request == null ? null : request.dueDate());
		String title = validateTitle(request == null ? null : request.title());
		String description = validateDescription(request == null ? null : request.description());
		TaskPriority priority = parsePriority(request == null ? null : request.priority(), TaskPriority.MEDIUM);
		List<ProjectMember> assignees = findActiveProjectAssignees(
				projectId,
				parseAssigneeIds(request == null ? null : request.assigneeIds())
		);
		User currentUser = findCurrentUser();
		Task task = taskRepository.saveAndFlush(new Task(project, title, description, priority, currentUser));
		if (!assignees.isEmpty()) {
			Instant assignedAt = Instant.now();
			taskAssigneeRepository.saveAll(assignees.stream()
					.map(member -> new TaskAssignee(task, member.getUser(), currentUser, assignedAt))
					.toList());
		}
		project.setUpdatedAt(Instant.now());
		notificationService.notifyTaskAssigned(task, assignees.stream().map(ProjectMember::getUser).toList());
		return toResponse(task, requireMembership(projectId));
	}

	@Transactional(readOnly = true)
	public TaskPageResponse getTasks(
			String projectIdValue,
			String keywordValue,
			String titleValue,
			String statusValue,
			String priorityValue,
			String assigneeIdValue,
			String startAtValue,
			String maxResultsValue
	) {
		UUID projectId = parseId(projectIdValue, "project_id");
		projectAccessService.findActiveProject(projectId);
		ProjectMember membership = requireMembership(projectId);
		int startAt = parsePagination(startAtValue, 0);
		int maxResults = parsePagination(maxResultsValue, DEFAULT_MAX_RESULTS);
		if (startAt < 0 || maxResults < 1 || maxResults > MAX_MAX_RESULTS) {
			throw new TaskManagementException("pagination", CommonValidationCode.INVALID_PAGINATION);
		}
		String keyword = validateKeyword(keywordValue != null ? keywordValue : titleValue);
		TaskStatus status = parseStatusFilter(statusValue);
		TaskPriority priority = parsePriorityFilter(priorityValue);
		UUID assigneeId = parseFilterId(assigneeIdValue);

		Specification<Task> specification = taskSpecification(projectId, keyword, status, priority, assigneeId);
		OffsetPageRequest pageable = new OffsetPageRequest(
				startAt,
				maxResults,
				Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))
		);
		Page<Task> page = taskRepository.findAll(specification, pageable);
		List<TaskResponse> items = toResponses(page.getContent(), membership);
		boolean last = (long) startAt + items.size() >= page.getTotalElements();
		return new TaskPageResponse(startAt, maxResults, page.getTotalElements(), last, items);
	}

	@Transactional(readOnly = true)
	public TaskResponse getTask(String taskIdValue) {
		Task task = findActiveTask(parseId(taskIdValue, "task_id"));
		ProjectMember membership = requireMembership(task.getProject().getId());
		return toResponse(task, membership);
	}

	@Transactional
	public TaskResponse updateTask(String taskIdValue, UpdateTaskRequest request) {
		Task task = findActiveTaskForUpdate(parseId(taskIdValue, "task_id"));
		taskAuthorizationService.requireTaskManager(task, findCurrentUser(), "UPDATE");
		requireExpectedVersion(task, request == null ? null : request.expectedVersion());
		validateDueDate(request == null ? null : request.dueDate());
		task.setTitle(validateTitle(request == null ? null : request.title()));
		task.setDescription(validateDescription(request == null ? null : request.description()));
		task.setPriority(parsePriority(request == null ? null : request.priority(), task.getPriority()));
		task.getProject().setUpdatedAt(Instant.now());
		taskRepository.saveAndFlush(task);
		return toResponse(task, requireMembership(task.getProject().getId()));
	}

	@Transactional
	public TaskResponse updateTaskStatus(String taskIdValue, UpdateTaskStatusRequest request) {
		Task task = findActiveTaskForUpdate(parseId(taskIdValue, "task_id"));
		taskAuthorizationService.requireTaskManager(task, findCurrentUser(), "CHANGE_STATUS");
		requireExpectedVersion(task, request == null ? null : request.expectedVersion());
		TaskStatus requestedStatus = parseTaskStatus(request == null ? null : request.status());
		if (!taskStateMachine.isAllowed(task.getStatus(), requestedStatus)) {
			List<String> allowedNextStatuses = taskStateMachine.allowedNextStatuses(task.getStatus())
					.stream()
					.map(TaskStatus::name)
					.toList();
			throw new TaskManagementException(
					TaskErrorCode.INVALID_TASK_STATUS_TRANSITION,
					new TaskStatusTransitionDetails(allowedNextStatuses)
			);
		}
		task.setStatus(requestedStatus);
		task.getProject().setUpdatedAt(Instant.now());
		taskRepository.saveAndFlush(task);
		notificationService.notifyTaskStatusChanged(task);
		if (requestedStatus == TaskStatus.DONE && webhookService != null) {
			webhookService.queueTaskDoneEvent(task);
		}
		return toResponse(task, requireMembership(task.getProject().getId()));
	}

	@Transactional
	public TaskResponse replaceTaskAssignees(String taskIdValue, UpdateTaskAssigneesRequest request) {
		Task task = findActiveTaskForUpdate(parseId(taskIdValue, "task_id"));
		UUID projectId = task.getProject().getId();
		requireEditor(projectId, "CHANGE_ASSIGNEE");
		requireExpectedVersion(task, request == null ? null : request.expectedVersion());
		List<UUID> requestedUserIds = parseAssigneeIds(request == null ? null : request.assigneeIds());
		List<ProjectMember> requestedMembers = findActiveProjectAssignees(projectId, requestedUserIds);
		Map<UUID, ProjectMember> requestedMembersByUserId = requestedMembers.stream()
				.collect(Collectors.toMap(member -> member.getUser().getId(), member -> member));
		List<TaskAssignee> currentAssignments = taskAssigneeRepository.findAllByTask_IdOrderByUser_Id(task.getId());
		Set<UUID> currentUserIds = currentAssignments.stream()
				.map(assignment -> assignment.getUser().getId())
				.collect(Collectors.toSet());
		List<UUID> removedUserIds = currentAssignments.stream()
				.map(assignment -> assignment.getUser().getId())
				.filter(userId -> !requestedMembersByUserId.containsKey(userId))
				.toList();
		if (!removedUserIds.isEmpty()) {
			taskAssigneeRepository.deleteByTaskIdAndUserIds(task.getId(), removedUserIds);
		}
		User currentUser = findCurrentUser();
		Instant assignedAt = Instant.now();
		List<TaskAssignee> additions = requestedMembers.stream()
				.filter(member -> !currentUserIds.contains(member.getUser().getId()))
				.map(member -> new TaskAssignee(task, member.getUser(), currentUser, assignedAt))
				.toList();
		if (!additions.isEmpty()) {
			taskAssigneeRepository.saveAll(additions);
		}
		task.setUpdatedAt(Instant.now());
		task.getProject().setUpdatedAt(Instant.now());
		taskRepository.saveAndFlush(task);
		notificationService.notifyTaskAssigned(
				task,
				additions.stream().map(TaskAssignee::getUser).toList()
		);
		return toResponse(task, requireMembership(projectId));
	}

	@Transactional
	public void deleteTask(String taskIdValue) {
		Task task = findActiveTaskForUpdate(parseId(taskIdValue, "task_id"));
		taskAuthorizationService.requireTaskManager(task, findCurrentUser(), "DELETE");
		taskCascadeCleanupService.deleteTask(task, Instant.now());
	}

	@Transactional
	public TaskWatcherResponse watchTask(String taskIdValue) {
		Task task = findActiveTask(parseId(taskIdValue, "task_id"));
		requireMembership(task.getProject().getId());
		UUID currentUserId = currentUserService.getCurrentUserId();
		if (taskWatcherRepository.existsByTask_IdAndUser_Id(task.getId(), currentUserId)) {
			throw new TaskManagementException(CommonErrorCode.CONFLICT);
		}
		TaskWatcher watcher = taskWatcherRepository.save(new TaskWatcher(task, findCurrentUser()));
		return taskMapper.toResponse(watcher);
	}

	@Transactional
	public void unwatchTask(String taskIdValue) {
		Task task = findActiveTask(parseId(taskIdValue, "task_id"));
		requireMembership(task.getProject().getId());
		TaskWatcher watcher = taskWatcherRepository
				.findByTask_IdAndUser_Id(task.getId(), currentUserService.getCurrentUserId())
				.orElseThrow(() -> new TaskManagementException(CommonErrorCode.NOT_FOUND, new ResourceErrorDetails("TASK_WATCHER")));
		taskWatcherRepository.delete(watcher);
	}

	private Specification<Task> taskSpecification(
			UUID projectId,
			String keyword,
			TaskStatus status,
			TaskPriority priority,
			UUID assigneeId
	) {
		return (root, query, criteriaBuilder) -> {
			List<Predicate> predicates = new java.util.ArrayList<>();
			predicates.add(criteriaBuilder.equal(root.get("project").get("id"), projectId));
			predicates.add(criteriaBuilder.isNull(root.get("deletedAt")));
			if (keyword != null) {
				predicates.add(criteriaBuilder.like(
						criteriaBuilder.lower(root.get("title")),
						"%" + escapeLike(keyword.toLowerCase()) + "%",
						'\\'
				));
			}
			if (status != null) {
				predicates.add(criteriaBuilder.equal(root.get("status"), status));
			}
			if (priority != null) {
				predicates.add(criteriaBuilder.equal(root.get("priority"), priority));
			}
			if (assigneeId != null) {
				var assignedTaskIds = query.subquery(UUID.class);
				var assignment = assignedTaskIds.from(TaskAssignee.class);
				assignedTaskIds.select(assignment.get("task").get("id"));
				assignedTaskIds.where(criteriaBuilder.equal(assignment.get("user").get("id"), assigneeId));
				predicates.add(root.get("id").in(assignedTaskIds));
			}
			return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
		};
	}

	private ProjectMember requireMembership(UUID projectId) {
		return projectMemberRepository.findByProject_IdAndUser_Id(projectId, currentUserService.getCurrentUserId())
				.orElseThrow(this::projectNotFound);
	}

	private void requireEditor(UUID projectId, String action) {
		ProjectRole role = projectMemberRepository.findByProject_IdAndUser_Id(projectId, currentUserService.getCurrentUserId())
				.map(ProjectMember::getRole)
				.orElseThrow(this::projectNotFound);
		if (role == ProjectRole.VIEWER) {
			throw forbidden("TASK", action);
		}
	}

	private Task findActiveTask(UUID taskId) {
		return taskRepository.findByIdAndDeletedAtIsNullAndProject_DeletedAtIsNull(taskId)
				.orElseThrow(this::taskNotFound);
	}

	private Task findActiveTaskForUpdate(UUID taskId) {
		return taskRepository.findActiveByIdForUpdate(taskId)
				.orElseThrow(this::taskNotFound);
	}

	private void requireExpectedVersion(Task task, Long expectedVersion) {
		if (expectedVersion == null || expectedVersion.longValue() != task.getVersion()) {
			throw new TaskManagementException(
					TaskErrorCode.TASK_VERSION_CONFLICT,
					new TaskVersionConflictDetails(task.getVersion())
			);
		}
	}

	private TaskResponse toResponse(Task task, ProjectMember membership) {
		List<TaskStatus> allowedNextStatuses = taskStateMachine.allowedNextStatuses(task.getStatus());
		List<TaskAssignee> assignments = taskAssigneeRepository.findAllByTask_IdOrderByUser_Id(task.getId());
		boolean isWatching = taskWatcherRepository.existsByTask_IdAndUser_Id(
				task.getId(),
				membership.getUser().getId()
		);
		return toResponse(
				task,
				allowedNextStatuses,
				toAssigneeResponses(task.getProject().getId(), assignments),
				taskAuthorizationService.canManageTask(task, membership),
				taskAuthorizationService.canRequestStatusTransition(task, membership),
				isWatching
		);
	}

	private List<TaskResponse> toResponses(List<Task> tasks, ProjectMember membership) {
		if (tasks.isEmpty()) {
			return List.of();
		}
		List<UUID> taskIds = tasks.stream().map(Task::getId).toList();
		List<TaskAssignee> assignments = taskAssigneeRepository.findAllByTask_IdInOrderByTask_IdAscUser_IdAsc(taskIds);
		Set<UUID> watchedTaskIds = new HashSet<>(taskWatcherRepository.findTaskIdsByTaskIdsAndUserId(
				taskIds,
				membership.getUser().getId()
		));
		Map<UUID, List<TaskAssignee>> assignmentsByTaskId = assignments.stream()
				.collect(Collectors.groupingBy(assignment -> assignment.getTask().getId()));
		Map<UUID, ProjectRole> rolesByUserId = findActiveAssigneeRoles(tasks.get(0).getProject().getId(), assignments);
		return tasks.stream()
				.map(task -> {
					List<TaskStatus> allowedNextStatuses = taskStateMachine.allowedNextStatuses(task.getStatus());
					List<TaskAssignee> taskAssignments = assignmentsByTaskId.getOrDefault(task.getId(), List.of());
					return toResponse(
							task,
							allowedNextStatuses,
							toAssigneeResponses(taskAssignments, rolesByUserId),
							taskAuthorizationService.canManageTask(task, membership),
							taskAuthorizationService.canRequestStatusTransition(task, membership),
							watchedTaskIds.contains(task.getId())
					);
				})
				.toList();
	}

	private TaskResponse toResponse(
			Task task,
			List<TaskStatus> allowedNextStatuses,
			List<TaskAssigneeResponse> assignees,
			boolean canManage,
			boolean canRequestStatusTransition,
			boolean isWatching
	) {
		return taskMapper.toResponse(
				task,
				allowedNextStatuses,
				assignees,
				canManage,
				canRequestStatusTransition,
				isWatching
		);
	}

	private List<TaskAssigneeResponse> toAssigneeResponses(UUID projectId, List<TaskAssignee> assignments) {
		return toAssigneeResponses(assignments, findActiveAssigneeRoles(projectId, assignments));
	}

	private List<TaskAssigneeResponse> toAssigneeResponses(
			List<TaskAssignee> assignments,
			Map<UUID, ProjectRole> rolesByUserId
	) {
		return assignments.stream()
				.filter(assignment -> rolesByUserId.containsKey(assignment.getUser().getId()))
				.map(assignment -> taskMapper.toResponse(
						assignment,
						rolesByUserId.get(assignment.getUser().getId())
				))
				.toList();
	}

	private User findCurrentUser() {
		return userRepository.findById(currentUserService.getCurrentUserId())
				.orElseThrow(() -> new TaskManagementException(CommonErrorCode.UNAUTHORIZED));
	}

	private List<UUID> parseAssigneeIds(List<String> assigneeIdValues) {
		if (assigneeIdValues == null) {
			return List.of();
		}
		LinkedHashSet<UUID> assigneeIds = new LinkedHashSet<>();
		for (String assigneeIdValue : assigneeIdValues) {
			assigneeIds.add(parseId(assigneeIdValue, "assignee_ids"));
		}
		return List.copyOf(assigneeIds);
	}

	private List<ProjectMember> findActiveProjectAssignees(UUID projectId, Collection<UUID> assigneeIds) {
		if (assigneeIds.isEmpty()) {
			return List.of();
		}
		Map<UUID, ProjectMember> membersByUserId = projectMemberRepository
				.findAllByProject_IdAndUser_IdIn(projectId, assigneeIds)
				.stream()
				.filter(member -> member.getUser().isActive())
				.collect(Collectors.toMap(member -> member.getUser().getId(), member -> member));
		if (membersByUserId.size() != assigneeIds.size()) {
			throw new TaskManagementException(TaskErrorCode.ASSIGNEE_NOT_PROJECT_MEMBER);
		}
		return assigneeIds.stream().map(membersByUserId::get).toList();
	}

	private Map<UUID, ProjectRole> findActiveAssigneeRoles(UUID projectId, Collection<TaskAssignee> assignments) {
		if (assignments.isEmpty()) {
			return Map.of();
		}
		List<UUID> assigneeIds = assignments.stream()
				.map(assignment -> assignment.getUser().getId())
				.distinct()
				.toList();
		return projectMemberRepository.findAllByProject_IdAndUser_IdIn(projectId, assigneeIds)
				.stream()
				.filter(member -> member.getUser().isActive())
				.collect(Collectors.toMap(member -> member.getUser().getId(), ProjectMember::getRole));
	}

	private String validateTitle(String title) {
		String normalized = title == null ? null : title.trim();
		if (normalized == null || normalized.isEmpty() || normalized.length() > 200) {
			throw new TaskManagementException("title", TaskValidationCode.TASK_TITLE_REQUIRED);
		}
		return normalized;
	}

	private String validateDescription(String description) {
		if (description == null) {
			return null;
		}
		String normalized = description.strip();
		if (normalized.isEmpty() || normalized.indexOf('\0') >= 0) {
			throw new TaskManagementException("description", TaskValidationCode.TASK_DESCRIPTION_INVALID);
		}
		return normalized;
	}

	private void validateDueDate(String dueDate) {
		if (dueDate != null) {
			throw new TaskManagementException("due_date", TaskValidationCode.DUE_DATE_NOT_SUPPORTED);
		}
	}

	private TaskPriority parsePriority(String value, TaskPriority defaultValue) {
		if (value == null) {
			return defaultValue;
		}
		try {
			return TaskPriority.valueOf(value);
		}
		catch (IllegalArgumentException exception) {
			throw new TaskManagementException("priority", TaskValidationCode.INVALID_TASK_PRIORITY);
		}
	}

	private TaskStatus parseStatusFilter(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return TaskStatus.valueOf(value);
		}
		catch (IllegalArgumentException exception) {
			throw new TaskManagementException("status", TaskValidationCode.INVALID_FILTER_VALUE);
		}
	}

	private TaskStatus parseTaskStatus(String value) {
		try {
			return TaskStatus.valueOf(value);
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new TaskManagementException("status", TaskValidationCode.INVALID_TASK_STATUS);
		}
	}

	private TaskPriority parsePriorityFilter(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return TaskPriority.valueOf(value);
		}
		catch (IllegalArgumentException exception) {
			throw new TaskManagementException("priority", TaskValidationCode.INVALID_FILTER_VALUE);
		}
	}

	private UUID parseFilterId(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		try {
			return UUID.fromString(value);
		}
		catch (IllegalArgumentException exception) {
			throw new TaskManagementException("assignee_id", TaskValidationCode.INVALID_FILTER_VALUE);
		}
	}

	private String validateKeyword(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		if (value.codePoints().anyMatch(Character::isISOControl)) {
			throw new TaskManagementException("keyword", TaskValidationCode.INVALID_SEARCH_KEYWORD);
		}
		return value.trim();
	}

	private UUID parseId(String value, String field) {
		try {
			return UUID.fromString(value);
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

	private String escapeLike(String value) {
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}

	private TaskManagementException forbidden(String resource, String action) {
		return new TaskManagementException(CommonErrorCode.FORBIDDEN, new AuthorizationErrorDetails(resource, action));
	}

	private TaskManagementException projectNotFound() {
		return new TaskManagementException(ProjectErrorCode.PROJECT_NOT_FOUND, new ResourceErrorDetails("PROJECT"));
	}

	private TaskManagementException taskNotFound() {
		return new TaskManagementException(TaskErrorCode.TASK_NOT_FOUND, new ResourceErrorDetails("TASK"));
	}
}
