package com.annguyentien.task_management.admin.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.admin.config.RootAdminBootstrapException;
import com.annguyentien.task_management.admin.config.RootAdminConfigurationCode;
import com.annguyentien.task_management.admin.config.RootAdminProperties;
import com.annguyentien.task_management.admin.error.AdminErrorCode;
import com.annguyentien.task_management.admin.repository.AdminInvariantLockRepository;
import com.annguyentien.task_management.auth.validation.AuthValidationCode;
import com.annguyentien.task_management.auth.validation.PasswordValidator;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.validation.EmailValidator;
import com.annguyentien.task_management.user.entity.SystemRole;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.user.service.UserService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RootAdminBootstrapService {

	private final RootAdminProperties properties;
	private final UserRepository userRepository;
	private final AdminInvariantLockRepository adminInvariantLockRepository;
	private final UserService userService;
	private final EmailValidator emailValidator;
	private final PasswordValidator passwordValidator;
	private final PasswordEncoder passwordEncoder;

	@Transactional
	public boolean bootstrap() {
		if (!properties.isEnabled()) {
			return false;
		}

		String email = validateEmail();
		String password = validatePassword();
		String fullName = validateFullName();
		int lockResult = adminInvariantLockRepository.acquireExclusiveTransactionLock();
		if (lockResult < 0) {
			throw configurationFailure(
					"Root administrator bootstrap lock could not be acquired (SQL Server result " + lockResult + ")."
			);
		}

		List<User> existingRoots = userRepository.findAllByRootAdminTrue();
		if (existingRoots.size() > 1) {
			throw new RootAdminBootstrapException(
					AdminErrorCode.ROOT_ADMIN_ALREADY_EXISTS.getKey(),
					"More than one root administrator exists; bootstrap cannot continue safely."
			);
		}

		User existingRoot = existingRoots.isEmpty() ? null : existingRoots.get(0);
		if (existingRoot != null) {
			if (!existingRoot.isActive() || existingRoot.getSystemRole() != SystemRole.ADMIN) {
				throw configurationFailure("The existing root administrator violates the required active ADMIN invariant.");
			}
			return false;
		}

		if (userRepository.existsByEmail(email)) {
			throw new RootAdminBootstrapException(
					AdminErrorCode.ROOT_ADMIN_ALREADY_EXISTS.getKey(),
					"The configured root administrator email already belongs to another account."
			);
		}

		User rootAdmin = new User(email, passwordEncoder.encode(password), fullName);
		rootAdmin.setActive(true);
		rootAdmin.setSystemRole(SystemRole.ADMIN);
		rootAdmin.setRootAdmin(true);
		userRepository.save(rootAdmin);
		return true;
	}

	private String validateEmail() {
		if (emailValidator.normalize(properties.getEmail()) == null) {
			throw new RootAdminBootstrapException(
					RootAdminConfigurationCode.ROOT_ADMIN_EMAIL_REQUIRED,
					"APP_ROOT_ADMIN_EMAIL must be configured when root bootstrap is enabled."
			);
		}
		try {
			return emailValidator.validateAndNormalize(properties.getEmail(), AuthValidationCode.EMAIL_INVALID);
		}
		catch (TaskManagementException exception) {
			throw configurationFailure("APP_ROOT_ADMIN_EMAIL must contain a valid email address.");
		}
	}

	private String validatePassword() {
		if (properties.getPassword() == null || properties.getPassword().isBlank()) {
			throw new RootAdminBootstrapException(
					RootAdminConfigurationCode.ROOT_ADMIN_PASSWORD_REQUIRED,
					"APP_ROOT_ADMIN_PASSWORD must be configured when root bootstrap is enabled."
			);
		}
		try {
			passwordValidator.validate("password", properties.getPassword());
			return properties.getPassword();
		}
		catch (TaskManagementException exception) {
			throw configurationFailure("APP_ROOT_ADMIN_PASSWORD does not satisfy the configured password policy.");
		}
	}

	private String validateFullName() {
		try {
			return userService.validateAndNormalizeFullName(properties.getFullName());
		}
		catch (TaskManagementException exception) {
			throw configurationFailure("APP_ROOT_ADMIN_FULL_NAME is required and must satisfy the User full-name policy.");
		}
	}

	private RootAdminBootstrapException configurationFailure(String message) {
		return new RootAdminBootstrapException(RootAdminConfigurationCode.ROOT_ADMIN_CONFIGURATION_REQUIRED, message);
	}
}
