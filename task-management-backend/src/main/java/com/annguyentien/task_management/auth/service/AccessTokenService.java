package com.annguyentien.task_management.auth.service;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.annguyentien.task_management.user.entity.User;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class AccessTokenService {

	private static final String HMAC_ALGORITHM = "HmacSHA256";
	private static final String HEADER_ALGORITHM = "alg";
	private static final String HEADER_TYPE = "typ";
	private static final String TOKEN_ALGORITHM_HS256 = "HS256";
	private static final String TOKEN_TYPE_JWT = "JWT";
	private static final String CLAIM_SUBJECT = "sub";
	private static final String CLAIM_EMAIL = "email";
	private static final String CLAIM_ISSUED_AT = "iat";
	private static final String CLAIM_EXPIRATION = "exp";

	private final ObjectMapper objectMapper;
	private final String secret;
	private final long expirationSeconds;

	public AccessTokenService(
			ObjectMapper objectMapper,
			@Value("${task-management.security.jwt.secret:local-dev-taskflow-jwt-secret-change-me-32-bytes}") String secret,
			@Value("${task-management.security.jwt.access-token-expiration-seconds:900}") long expirationSeconds
	) {
		this.objectMapper = objectMapper;
		this.secret = secret;
		this.expirationSeconds = expirationSeconds;
	}

	public String createAccessToken(User user) {
		Instant now = Instant.now();
		long issuedAt = now.getEpochSecond();
		long expiresAt = now.plusSeconds(expirationSeconds).getEpochSecond();

		String header = encodeJson(Map.of(
				HEADER_ALGORITHM, TOKEN_ALGORITHM_HS256,
				HEADER_TYPE, TOKEN_TYPE_JWT
		));
		String payload = encodeJson(Map.of(
				CLAIM_SUBJECT, user.getId().toString(),
				CLAIM_EMAIL, user.getEmail(),
				CLAIM_ISSUED_AT, issuedAt,
				CLAIM_EXPIRATION, expiresAt
		));
		String signingInput = header + "." + payload;
		return signingInput + "." + sign(signingInput);
	}

	public Optional<UUID> validateAccessToken(String accessToken) {
		if (accessToken == null || accessToken.trim().isEmpty()) {
			return Optional.empty();
		}

		String[] parts = accessToken.split("\\.");
		if (parts.length != 3) {
			return Optional.empty();
		}

		String signingInput = parts[0] + "." + parts[1];
		if (!constantTimeEquals(sign(signingInput), parts[2])) {
			return Optional.empty();
		}

		try {
			JsonNode payload = objectMapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
			if (!payload.hasNonNull(CLAIM_SUBJECT) || !payload.hasNonNull(CLAIM_EXPIRATION)) {
				return Optional.empty();
			}
			if (payload.get(CLAIM_EXPIRATION).asLong() <= Instant.now().getEpochSecond()) {
				return Optional.empty();
			}
			return Optional.of(UUID.fromString(payload.get(CLAIM_SUBJECT).asText()));
		}
		catch (Exception exception) {
			return Optional.empty();
		}
	}

	public long getExpirationSeconds() {
		return expirationSeconds;
	}

	private String encodeJson(Map<String, Object> value) {
		try {
			return base64Url(objectMapper.writeValueAsBytes(value));
		}
		catch (JsonProcessingException exception) {
			throw new IllegalStateException("Unable to create access token payload.", exception);
		}
	}

	private String sign(String signingInput) {
		try {
			Mac mac = Mac.getInstance(HMAC_ALGORITHM);
			mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
			return base64Url(mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8)));
		}
		catch (Exception exception) {
			throw new IllegalStateException("Unable to sign access token.", exception);
		}
	}

	private String base64Url(byte[] value) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
	}

	private boolean constantTimeEquals(String expected, String actual) {
		return Arrays.equals(
				expected.getBytes(StandardCharsets.UTF_8),
				actual.getBytes(StandardCharsets.UTF_8)
		);
	}
}
