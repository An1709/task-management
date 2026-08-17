package com.annguyentien.task_management.user.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.validation.EmailValidator;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.user.dto.request.UpdateCurrentUserRequest;
import com.annguyentien.task_management.user.dto.response.UserResponse;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.error.UserErrorCode;
import com.annguyentien.task_management.user.mapper.UserMapper;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.user.validation.UserValidationCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserService {

	private final UserRepository userRepository;
	private final UserMapper userMapper;
	private final CurrentUserService currentUserService;
	private final EmailValidator emailValidator;

	@Transactional(readOnly = true)
	public Optional<User> findByEmail(String email) {
		String normalizedEmail = emailValidator.normalize(email);
		if (normalizedEmail == null) {
			return Optional.empty();
		}
		return findByNormalizedEmail(normalizedEmail);
	}

	@Transactional(readOnly = true)
	public Optional<User> findByNormalizedEmail(String normalizedEmail) {
		if (normalizedEmail == null) {
			return Optional.empty();
		}
		return userRepository.findByEmail(normalizedEmail);
	}

	@Transactional(readOnly = true)
	public User findById(UUID id) {
		return userRepository.findById(id)
				.orElseThrow(() -> new TaskManagementException(UserErrorCode.USER_NOT_FOUND, new ResourceErrorDetails("USER")));
	}

	@Transactional
	public User createUserForRegistration(String normalizedEmail, String passwordHash, String fullName) {
		String normalizedFullName = validateAndNormalizeFullName(fullName);

		if (userRepository.existsByEmail(normalizedEmail)) {
			throw new TaskManagementException(UserErrorCode.EMAIL_ALREADY_EXISTS);
		}

		return userRepository.save(new User(normalizedEmail, passwordHash, normalizedFullName));
	}

	public UserResponse toResponse(User user) {
		return userMapper.toResponse(user);
	}

	@Transactional(readOnly = true)
	public UserResponse getCurrentUserProfile() {
		return userMapper.toResponse(findCurrentUser());
	}

	@Transactional
	public UserResponse updateCurrentUserProfile(UpdateCurrentUserRequest request) {
		User user = findCurrentUser();
		user.setFullName(validateAndNormalizeFullName(request == null ? null : request.fullName()));
		user.setAvatarUrl(normalizeAvatarUrl(request == null ? null : request.avatarUrl()));
		return userMapper.toResponse(user);
	}

	private User findCurrentUser() {
		UUID currentUserId = currentUserService.getCurrentUserId();
		return userRepository.findById(currentUserId)
				.orElseThrow(() -> new TaskManagementException(CommonErrorCode.UNAUTHORIZED));
	}

	public String validateAndNormalizeFullName(String fullName) {
		if (fullName == null || fullName.trim().isEmpty()) {
			throw new TaskManagementException("full_name", UserValidationCode.FULL_NAME_REQUIRED);
		}
		String normalizedFullName = fullName.trim();
		if (normalizedFullName.length() > 150) {
			throw new TaskManagementException("full_name", UserValidationCode.FULL_NAME_TOO_LONG);
		}
		return normalizedFullName;
	}

	public String normalizeAvatarUrl(String avatarUrl) {
		if (avatarUrl == null) {
			return null;
		}
		String trimmedAvatarUrl = avatarUrl.trim();
		if (trimmedAvatarUrl.isEmpty()) {
			return null;
		}
		try {
			URI uri = new URI(trimmedAvatarUrl);
			if (!uri.isAbsolute() || (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme()))) {
				throw new TaskManagementException("avatar_url", UserValidationCode.AVATAR_URL_INVALID);
			}
			return trimmedAvatarUrl;
		}
		catch (URISyntaxException exception) {
			throw new TaskManagementException("avatar_url", UserValidationCode.AVATAR_URL_INVALID);
		}
	}
}
