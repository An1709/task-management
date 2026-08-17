package com.annguyentien.task_management.admin.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.admin.dto.request.CreateAdminUserRequest;
import com.annguyentien.task_management.admin.dto.request.ResetUserPasswordRequest;
import com.annguyentien.task_management.admin.dto.request.UpdateAdminUserRequest;
import com.annguyentien.task_management.admin.dto.request.UpdateSystemRoleRequest;
import com.annguyentien.task_management.admin.dto.request.UpdateUserStatusRequest;
import com.annguyentien.task_management.admin.dto.response.AdminUserPageResponse;
import com.annguyentien.task_management.admin.dto.response.AdminUserResponse;
import com.annguyentien.task_management.admin.error.AdminErrorCode;
import com.annguyentien.task_management.admin.mapper.AdminUserMapper;
import com.annguyentien.task_management.admin.repository.AdminInvariantLockRepository;
import com.annguyentien.task_management.admin.validation.AdminValidationCode;
import com.annguyentien.task_management.auth.service.RefreshTokenService;
import com.annguyentien.task_management.auth.validation.AuthValidationCode;
import com.annguyentien.task_management.auth.validation.PasswordValidator;
import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.AuthorizationErrorDetails;
import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.persistence.OffsetPageRequest;
import com.annguyentien.task_management.common.validation.CommonValidationCode;
import com.annguyentien.task_management.common.validation.EmailValidator;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.task.service.TaskAssigneeService;
import com.annguyentien.task_management.user.entity.SystemRole;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.error.UserErrorCode;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.user.service.UserService;

import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminUserService {

	private static final int DEFAULT_MAX_RESULTS = 20;
	private static final int MAX_MAX_RESULTS = 100;

	private final UserRepository userRepository;
	private final AdminInvariantLockRepository adminInvariantLockRepository;
	private final UserService userService;
	private final AdminUserMapper adminUserMapper;
	private final CurrentUserService currentUserService;
	private final EmailValidator emailValidator;
	private final PasswordValidator passwordValidator;
	private final PasswordEncoder passwordEncoder;
	private final RefreshTokenService refreshTokenService;
	private final TaskAssigneeService taskAssigneeService;

	@Transactional(readOnly = true)
	public AdminUserPageResponse getUsers(
			String searchValue,
			String activeValue,
			String systemRoleValue,
			String rootAdminValue,
			String startAtValue,
			String maxResultsValue,
			String sortByValue,
			String sortDirectionValue
	) {
		requireAdmin("LIST");
		int startAt = parsePagination(startAtValue, 0);
		int maxResults = parsePagination(maxResultsValue, DEFAULT_MAX_RESULTS);
		if (startAt < 0 || maxResults < 1 || maxResults > MAX_MAX_RESULTS) {
			throw new TaskManagementException("pagination", CommonValidationCode.INVALID_PAGINATION);
		}

		String search = normalizeSearch(searchValue);
		Boolean active = parseBooleanFilter(activeValue, "is_active");
		SystemRole systemRole = parseOptionalSystemRole(systemRoleValue);
		Boolean rootAdmin = parseBooleanFilter(rootAdminValue, "is_root_admin");
		String sortProperty = parseSortProperty(sortByValue);
		Sort.Direction sortDirection = parseSortDirection(sortDirectionValue);
		Sort sort = Sort.by(new Sort.Order(sortDirection, sortProperty), new Sort.Order(Sort.Direction.ASC, "id"));
		OffsetPageRequest pageable = new OffsetPageRequest(startAt, maxResults, sort);
		Page<User> page = userRepository.findAll(userSpecification(search, active, systemRole, rootAdmin), pageable);
		List<AdminUserResponse> items = page.getContent().stream().map(adminUserMapper::toResponse).toList();
		boolean last = (long) startAt + items.size() >= page.getTotalElements();
		return new AdminUserPageResponse(startAt, maxResults, page.getTotalElements(), last, items);
	}

	@Transactional(readOnly = true)
	public AdminUserResponse getUser(String userIdValue) {
		requireAdmin("READ");
		return adminUserMapper.toResponse(findUser(parseId(userIdValue)));
	}

	@Transactional
	public AdminUserResponse createUser(CreateAdminUserRequest request) {
		UUID actorId = currentUserService.getCurrentUserId();
		acquireAdminInvariantLock();
		User actor = requireAdmin(actorId, "CREATE");
		String normalizedEmail = validateAndNormalizeEmail(request == null ? null : request.email());
		String rawPassword = request == null ? null : request.password();
		passwordValidator.validate("password", rawPassword);
		String fullName = userService.validateAndNormalizeFullName(request == null ? null : request.fullName());
		String avatarUrl = userService.normalizeAvatarUrl(request == null ? null : request.avatarUrl());
		SystemRole systemRole = parseCreateSystemRole(request == null ? null : request.systemRole());
		boolean active = request == null || request.active() == null || request.active();

		if (systemRole == SystemRole.ADMIN) {
			if (!actor.isRootAdmin()) {
				throw new TaskManagementException(AdminErrorCode.ADMIN_ACCOUNT_REQUIRED);
			}
		}
		if (userRepository.existsByEmail(normalizedEmail)) {
			throw new TaskManagementException(UserErrorCode.EMAIL_ALREADY_EXISTS);
		}

		User user = new User(normalizedEmail, passwordEncoder.encode(rawPassword), fullName);
		user.setAvatarUrl(avatarUrl);
		user.setActive(active);
		user.setSystemRole(systemRole);
		user.setRootAdmin(false);
		return adminUserMapper.toResponse(userRepository.save(user));
	}

	@Transactional
	public AdminUserResponse updateUser(String userIdValue, UpdateAdminUserRequest request) {
		User actor = requireAdmin("UPDATE");
		User target = findUser(parseId(userIdValue));
		if (target.isRootAdmin() && !actor.isRootAdmin()) {
			throw protectedRoot("UPDATE");
		}
		if (request == null) {
			return adminUserMapper.toResponse(target);
		}

		if (request.email() != null) {
			String normalizedEmail = validateAndNormalizeEmail(request.email());
			if (!normalizedEmail.equals(target.getEmail()) && userRepository.existsByEmail(normalizedEmail)) {
				throw new TaskManagementException(UserErrorCode.EMAIL_ALREADY_EXISTS);
			}
			target.setEmail(normalizedEmail);
		}
		if (request.fullName() != null) {
			target.setFullName(userService.validateAndNormalizeFullName(request.fullName()));
		}
		if (request.avatarUrl() != null) {
			target.setAvatarUrl(userService.normalizeAvatarUrl(request.avatarUrl()));
		}
		return adminUserMapper.toResponse(target);
	}

	@Transactional
	public AdminUserResponse updateStatus(String userIdValue, UpdateUserStatusRequest request) {
		boolean requestedActive = requireActiveValue(request);
		UUID actorId = currentUserService.getCurrentUserId();
		acquireAdminInvariantLock();
		User actor = requireAdmin(actorId, "CHANGE_STATUS");
		User target = findUser(parseId(userIdValue));

		if (!requestedActive && target.isRootAdmin()) {
			throw protectedRoot("DEACTIVATE");
		}
		if (!requestedActive && target.getId().equals(actor.getId())) {
			throw new TaskManagementException(AdminErrorCode.CANNOT_MODIFY_OWN_ADMIN_STATUS);
		}
		if (target.getSystemRole() == SystemRole.ADMIN && !actor.isRootAdmin() && target.isActive() != requestedActive) {
			throw new TaskManagementException(AdminErrorCode.ADMIN_ACCOUNT_REQUIRED);
		}
		if (!requestedActive && target.isActive() && target.getSystemRole() == SystemRole.ADMIN) {
			requireAnotherActiveAdmin();
		}

		target.setActive(requestedActive);
		if (!requestedActive) {
			taskAssigneeService.removeActiveAssignmentsForInactiveUser(target.getId());
			refreshTokenService.revokeAllActiveTokensForUser(target.getId());
		}
		return adminUserMapper.toResponse(target);
	}

	@Transactional
	public AdminUserResponse updateSystemRole(String userIdValue, UpdateSystemRoleRequest request) {
		SystemRole requestedRole = parseRequiredSystemRole(request == null ? null : request.systemRole());
		UUID actorId = currentUserService.getCurrentUserId();
		acquireAdminInvariantLock();
		User actor = requireAdmin(actorId, "CHANGE_SYSTEM_ROLE");
		User target = findUser(parseId(userIdValue));

		if (!actor.isRootAdmin()) {
			throw new TaskManagementException(AdminErrorCode.ADMIN_ACCOUNT_REQUIRED);
		}
		if (target.isRootAdmin() && requestedRole != SystemRole.ADMIN) {
			throw protectedRoot("DEMOTE");
		}
		if (target.getId().equals(actor.getId()) && requestedRole != target.getSystemRole()) {
			throw new TaskManagementException(AdminErrorCode.CANNOT_MODIFY_OWN_ADMIN_STATUS);
		}
		if (target.getSystemRole() == requestedRole) {
			return adminUserMapper.toResponse(target);
		}
		if (target.getSystemRole() == SystemRole.ADMIN && target.isActive() && requestedRole == SystemRole.USER) {
			requireAnotherActiveAdmin();
		}

		target.setSystemRole(requestedRole);
		return adminUserMapper.toResponse(target);
	}

	@Transactional
	public void resetPassword(String userIdValue, ResetUserPasswordRequest request) {
		User actor = requireAdmin("RESET_PASSWORD");
		User target = findUser(parseId(userIdValue));
		if (target.isRootAdmin() && !actor.isRootAdmin()) {
			throw protectedRoot("RESET_PASSWORD");
		}
		if (target.getSystemRole() == SystemRole.ADMIN && !actor.isRootAdmin()) {
			throw new TaskManagementException(AdminErrorCode.ADMIN_ACCOUNT_REQUIRED);
		}

		String rawPassword = request == null ? null : request.newPassword();
		passwordValidator.validate("new_password", rawPassword);
		target.setPasswordHash(passwordEncoder.encode(rawPassword));
		refreshTokenService.revokeAllActiveTokensForUser(target.getId());
	}

	@Transactional
	public void archiveUser(String userIdValue) {
		UUID actorId = currentUserService.getCurrentUserId();
		acquireAdminInvariantLock();
		User actor = requireAdmin(actorId, "ARCHIVE");
		User target = findUser(parseId(userIdValue));
		if (target.isRootAdmin()) {
			throw protectedRoot("ARCHIVE");
		}
		if (target.getId().equals(actor.getId())) {
			throw new TaskManagementException(AdminErrorCode.CANNOT_MODIFY_OWN_ADMIN_STATUS);
		}
		if (target.getSystemRole() == SystemRole.ADMIN && !actor.isRootAdmin()) {
			throw new TaskManagementException(AdminErrorCode.ADMIN_ACCOUNT_REQUIRED);
		}
		if (target.isActive() && target.getSystemRole() == SystemRole.ADMIN) {
			requireAnotherActiveAdmin();
		}

		target.setActive(false);
		taskAssigneeService.removeActiveAssignmentsForInactiveUser(target.getId());
		refreshTokenService.revokeAllActiveTokensForUser(target.getId());
	}

	private Specification<User> userSpecification(
			String search,
			Boolean active,
			SystemRole systemRole,
			Boolean rootAdmin
	) {
		return (root, query, criteriaBuilder) -> {
			List<Predicate> predicates = new ArrayList<>();
			if (search != null) {
				String pattern = "%" + escapeLike(search.toLowerCase(Locale.ROOT)) + "%";
				predicates.add(criteriaBuilder.or(
						criteriaBuilder.like(criteriaBuilder.lower(root.get("email")), pattern, '\\'),
						criteriaBuilder.like(criteriaBuilder.lower(root.get("fullName")), pattern, '\\')
				));
			}
			if (active != null) {
				predicates.add(criteriaBuilder.equal(root.get("active"), active));
			}
			if (systemRole != null) {
				predicates.add(criteriaBuilder.equal(root.get("systemRole"), systemRole));
			}
			if (rootAdmin != null) {
				predicates.add(criteriaBuilder.equal(root.get("rootAdmin"), rootAdmin));
			}
			return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
		};
	}

	private User requireAdmin(String action) {
		return requireAdmin(currentUserService.getCurrentUserId(), action);
	}

	private User requireAdmin(UUID actorId, String action) {
		User actor = userRepository.findById(actorId)
				.orElseThrow(() -> new TaskManagementException(CommonErrorCode.UNAUTHORIZED));
		if (!actor.isActive() || actor.getSystemRole() != SystemRole.ADMIN) {
			throw new TaskManagementException(
					CommonErrorCode.FORBIDDEN,
					new AuthorizationErrorDetails("ADMIN_USER", action)
			);
		}
		return actor;
	}

	private User findUser(UUID userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new TaskManagementException(
						UserErrorCode.USER_NOT_FOUND,
						new ResourceErrorDetails("USER")
				));
	}

	private UUID parseId(String value) {
		try {
			return UUID.fromString(value);
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new TaskManagementException("user_id", CommonValidationCode.INVALID_ID_FORMAT);
		}
	}

	private String validateAndNormalizeEmail(String value) {
		if (emailValidator.normalize(value) == null) {
			throw new TaskManagementException("email", AdminValidationCode.EMAIL_REQUIRED);
		}
		return emailValidator.validateAndNormalize(value, AuthValidationCode.EMAIL_INVALID);
	}

	private SystemRole parseCreateSystemRole(String value) {
		return value == null ? SystemRole.USER : parseRequiredSystemRole(value);
	}

	private SystemRole parseRequiredSystemRole(String value) {
		try {
			return SystemRole.valueOf(value);
		}
		catch (IllegalArgumentException | NullPointerException exception) {
			throw new TaskManagementException("system_role", AdminValidationCode.INVALID_SYSTEM_ROLE);
		}
	}

	private SystemRole parseOptionalSystemRole(String value) {
		if (value == null) {
			return null;
		}
		return parseRequiredSystemRole(value);
	}

	private boolean requireActiveValue(UpdateUserStatusRequest request) {
		if (request == null || request.active() == null) {
			throw new TaskManagementException("is_active", AdminValidationCode.INVALID_FILTER_VALUE);
		}
		return request.active();
	}

	private Boolean parseBooleanFilter(String value, String field) {
		if (value == null) {
			return null;
		}
		if ("true".equalsIgnoreCase(value)) {
			return true;
		}
		if ("false".equalsIgnoreCase(value)) {
			return false;
		}
		throw new TaskManagementException(field, AdminValidationCode.INVALID_FILTER_VALUE);
	}

	private String normalizeSearch(String value) {
		if (value == null || value.isBlank()) {
			return null;
		}
		if (value.codePoints().anyMatch(Character::isISOControl)) {
			throw new TaskManagementException("search", AdminValidationCode.INVALID_FILTER_VALUE);
		}
		return value.trim();
	}

	private String parseSortProperty(String value) {
		if (value == null || value.isBlank()) {
			return "createdAt";
		}
		return switch (value) {
			case "created_at" -> "createdAt";
			case "updated_at" -> "updatedAt";
			case "email" -> "email";
			case "full_name" -> "fullName";
			default -> throw new TaskManagementException("sort_by", AdminValidationCode.INVALID_FILTER_VALUE);
		};
	}

	private Sort.Direction parseSortDirection(String value) {
		if (value == null || value.isBlank()) {
			return Sort.Direction.DESC;
		}
		try {
			return Sort.Direction.valueOf(value);
		}
		catch (IllegalArgumentException exception) {
			throw new TaskManagementException("sort_direction", AdminValidationCode.INVALID_FILTER_VALUE);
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

	private void requireAnotherActiveAdmin() {
		if (userRepository.countBySystemRoleAndActiveTrue(SystemRole.ADMIN) <= 1) {
			throw new TaskManagementException(AdminErrorCode.LAST_ACTIVE_ADMIN_REQUIRED);
		}
	}

	private void acquireAdminInvariantLock() {
		if (adminInvariantLockRepository.acquireExclusiveTransactionLock() < 0) {
			throw new TaskManagementException(CommonErrorCode.CONFLICT);
		}
	}

	private TaskManagementException protectedRoot(String action) {
		return new TaskManagementException(
				AdminErrorCode.ROOT_ADMIN_PROTECTED,
				new AuthorizationErrorDetails("USER", action)
		);
	}

	private String escapeLike(String value) {
		return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
	}
}
