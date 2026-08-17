package com.annguyentien.task_management.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.auth.dto.request.LoginRequest;
import com.annguyentien.task_management.auth.dto.request.RegisterRequest;
import com.annguyentien.task_management.auth.dto.response.LoginResponse;
import com.annguyentien.task_management.auth.dto.response.TokenResponse;
import com.annguyentien.task_management.auth.error.AuthErrorCode;
import com.annguyentien.task_management.auth.service.RefreshTokenService.RefreshTokenRotation;
import com.annguyentien.task_management.auth.validation.AuthValidationCode;
import com.annguyentien.task_management.auth.validation.PasswordValidator;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.common.validation.EmailValidator;
import com.annguyentien.task_management.user.dto.response.UserResponse;
import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.service.UserService;

@Service
public class AuthService {

	private final UserService userService;
	private final EmailValidator emailValidator;
	private final PasswordEncoder passwordEncoder;
	private final AccessTokenService accessTokenService;
	private final RefreshTokenService refreshTokenService;
	private final PasswordValidator passwordValidator;

	public AuthService(
			UserService userService,
			EmailValidator emailValidator,
			PasswordEncoder passwordEncoder,
			AccessTokenService accessTokenService,
			RefreshTokenService refreshTokenService,
			PasswordValidator passwordValidator
	) {
		this.userService = userService;
		this.emailValidator = emailValidator;
		this.passwordEncoder = passwordEncoder;
		this.accessTokenService = accessTokenService;
		this.refreshTokenService = refreshTokenService;
		this.passwordValidator = passwordValidator;
	}

	@Transactional
	public UserResponse register(RegisterRequest request) {
		String rawPassword = request == null ? null : request.password();
		passwordValidator.validate("password", rawPassword);
		String normalizedEmail = emailValidator.validateAndNormalize(
				request == null ? null : request.email(),
				AuthValidationCode.EMAIL_INVALID
		);
		String passwordHash = passwordEncoder.encode(rawPassword);
		User user = userService.createUserForRegistration(normalizedEmail, passwordHash, request.fullName());
		return userService.toResponse(user);
	}

	@Transactional
	public AuthTokenIssue<LoginResponse> login(LoginRequest request) {
		String normalizedEmail = emailValidator.validateAndNormalize(
				request == null ? null : request.email(),
				AuthValidationCode.EMAIL_INVALID
		);
		String rawPassword = request == null ? null : request.password();
		passwordValidator.validate("password", rawPassword);

		User user = userService.findByNormalizedEmail(normalizedEmail)
				.orElseThrow(this::invalidCredentials);

		if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
			throw invalidCredentials();
		}

		if (!user.isActive()) {
			throw new TaskManagementException(AuthErrorCode.ACCOUNT_INACTIVE);
		}

		String accessToken = accessTokenService.createAccessToken(user);
		String refreshToken = refreshTokenService.createRefreshToken(user);
		return new AuthTokenIssue<>(
				new LoginResponse(
						accessToken,
						"Bearer",
						accessTokenService.getExpirationSeconds(),
						userService.toResponse(user)
				),
				refreshToken
		);
	}

	@Transactional(noRollbackFor = TaskManagementException.class)
	public AuthTokenIssue<TokenResponse> refresh(String rawRefreshToken) {
		RefreshTokenRotation rotation = refreshTokenService.rotateRefreshToken(rawRefreshToken);
		String accessToken = accessTokenService.createAccessToken(rotation.newToken().getUser());
		return new AuthTokenIssue<>(
				new TokenResponse(
						accessToken,
						"Bearer",
						accessTokenService.getExpirationSeconds()
				),
				rotation.rawRefreshToken()
		);
	}

	@Transactional
	public void logout(String rawRefreshToken) {
		refreshTokenService.revokeForLogout(rawRefreshToken);
	}

	private TaskManagementException invalidCredentials() {
		return new TaskManagementException(AuthErrorCode.INVALID_CREDENTIALS);
	}
}
