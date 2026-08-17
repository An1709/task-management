package com.annguyentien.task_management.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.auth.entity.RefreshToken;
import com.annguyentien.task_management.auth.error.AuthErrorCode;
import com.annguyentien.task_management.auth.repository.RefreshTokenRepository;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.user.entity.User;

@Service
public class RefreshTokenService {

	private static final int REFRESH_TOKEN_BYTE_LENGTH = 32;

	private final RefreshTokenRepository refreshTokenRepository;
	private final SecureRandom secureRandom = new SecureRandom();
	private final long expirationSeconds;
	private final Duration duplicateRefreshGraceWindow;

	public RefreshTokenService(
			RefreshTokenRepository refreshTokenRepository,
			@Value("${task-management.security.refresh-token-expiration-seconds:604800}") long expirationSeconds,
			@Value("${task-management.security.refresh-token-duplicate-grace-seconds:5}") long duplicateRefreshGraceSeconds
	) {
		this.refreshTokenRepository = refreshTokenRepository;
		this.expirationSeconds = expirationSeconds;
		this.duplicateRefreshGraceWindow = Duration.ofSeconds(duplicateRefreshGraceSeconds);
	}

	@Transactional
	public String createRefreshToken(User user) {
		String rawToken = generateRawToken();
		String tokenHash = hashToken(rawToken);
		refreshTokenRepository.save(new RefreshToken(
				user,
				tokenHash,
				Instant.now().plusSeconds(expirationSeconds),
				generateIdentity(),
				generateIdentity()
		));
		return rawToken;
	}

	@Transactional(noRollbackFor = TaskManagementException.class)
	public RefreshTokenRotation rotateRefreshToken(String rawToken) {
		RefreshToken currentToken = findTokenForRefresh(rawToken);

		if (!currentToken.getUser().isActive()) {
			throw new TaskManagementException(AuthErrorCode.ACCOUNT_INACTIVE);
		}

		String newRawToken = generateRawToken();
		RefreshToken newToken = refreshTokenRepository.save(new RefreshToken(
				currentToken.getUser(),
				hashToken(newRawToken),
				Instant.now().plusSeconds(expirationSeconds),
				currentToken.getSessionId(),
				currentToken.getFamilyId()
		));

		currentToken.setRevokedAt(Instant.now());
		currentToken.setReplacedByToken(newToken);
		refreshTokenRepository.save(currentToken);

		return new RefreshTokenRotation(currentToken, newToken, newRawToken);
	}

	@Transactional
	public void revokeForLogout(String rawToken) {
		if (isBlank(rawToken)) {
			return;
		}

		RefreshToken refreshToken = refreshTokenRepository.findByTokenHash(hashToken(rawToken))
				.orElse(null);

		if (refreshToken == null || refreshToken.getRevokedAt() != null || !refreshToken.getExpiresAt().isAfter(Instant.now())) {
			return;
		}

		revokeActiveTokensForSessionAndFamily(
				refreshToken.getUser().getId(),
				refreshToken.getSessionId(),
				refreshToken.getFamilyId()
		);
	}

	@Transactional
	public void revokeAllActiveTokensForUser(UUID userId) {
		Instant now = Instant.now();
		refreshTokenRepository.findByUser_IdAndRevokedAtIsNullAndExpiresAtAfter(userId, now)
				.forEach(activeToken -> activeToken.setRevokedAt(now));
	}

	private void revokeActiveTokensForSessionAndFamily(UUID userId, UUID sessionId, UUID familyId) {
		Instant now = Instant.now();
		refreshTokenRepository.findByUser_IdAndSessionIdAndFamilyIdAndRevokedAtIsNull(
				userId,
				sessionId,
				familyId
		)
				.forEach(activeToken -> activeToken.setRevokedAt(now));
	}

	public String hashToken(String rawToken) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
			return Base64.getUrlEncoder().withoutPadding().encodeToString(hash);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available.", exception);
		}
	}

	private String generateRawToken() {
		byte[] tokenBytes = new byte[REFRESH_TOKEN_BYTE_LENGTH];
		secureRandom.nextBytes(tokenBytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
	}

	private UUID generateIdentity() {
		return new UUID(secureRandom.nextLong(), secureRandom.nextLong());
	}

	private RefreshToken findTokenForRefresh(String rawToken) {
		if (isBlank(rawToken)) {
			throw refreshTokenInvalid();
		}

		RefreshToken refreshToken = refreshTokenRepository.findByTokenHashForUpdate(hashToken(rawToken))
				.orElseThrow(this::refreshTokenInvalid);

		if (refreshToken.getRevokedAt() != null) {
			if (refreshToken.getCompromisedAt() != null) {
				throw new TaskManagementException(AuthErrorCode.REFRESH_TOKEN_REUSE_DETECTED);
			}
			if (refreshToken.getReplacedByToken() != null) {
				if (isInsideDuplicateRefreshGraceWindow(refreshToken)) {
					throw refreshTokenInvalid();
				}
				handleConfirmedReuse(refreshToken);
				throw new TaskManagementException(AuthErrorCode.REFRESH_TOKEN_REUSE_DETECTED);
			}
			throw refreshTokenInvalid();
		}

		if (!refreshToken.getExpiresAt().isAfter(Instant.now())) {
			throw refreshTokenInvalid();
		}

		return refreshToken;
	}

	private TaskManagementException refreshTokenInvalid() {
		return new TaskManagementException(AuthErrorCode.REFRESH_TOKEN_INVALID);
	}

	private boolean isBlank(String value) {
		return value == null || value.trim().isEmpty();
	}

	private boolean isInsideDuplicateRefreshGraceWindow(RefreshToken refreshToken) {
		Instant graceWindowStart = Instant.now().minus(duplicateRefreshGraceWindow);
		return !refreshToken.getRevokedAt().isBefore(graceWindowStart);
	}

	private void handleConfirmedReuse(RefreshToken refreshToken) {
		UUID userId = refreshToken.getUser().getId();
		UUID sessionId = refreshToken.getSessionId();
		UUID familyId = refreshToken.getFamilyId();
		Instant compromisedAt = Instant.now();

		if (refreshTokenRepository.markFamilyCompromisedIfNotYet(userId, sessionId, familyId, compromisedAt) > 0) {
			revokeActiveTokensForSessionAndFamily(userId, sessionId, familyId);
		}
	}

	public record RefreshTokenRotation(
			RefreshToken oldToken,
			RefreshToken newToken,
			String rawRefreshToken
	) {
	}
}
