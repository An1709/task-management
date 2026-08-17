package com.annguyentien.task_management.websocket.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.annguyentien.task_management.auth.config.RefreshTokenCookieProperties;
import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.security.service.CurrentUserService;
import com.annguyentien.task_management.user.repository.UserRepository;
import com.annguyentien.task_management.websocket.dto.response.WebSocketTicketResponse;

@Service
public class WebSocketTicketService {

	private static final int TICKET_BYTE_LENGTH = 32;

	private final CurrentUserService currentUserService;
	private final UserRepository userRepository;
	private final RefreshTokenCookieProperties refreshTokenCookieProperties;
	private final SecureRandom secureRandom = new SecureRandom();
	private final long expirationSeconds;
	private final ConcurrentHashMap<String, WebSocketTicket> tickets = new ConcurrentHashMap<>();

	public WebSocketTicketService(
			CurrentUserService currentUserService,
			UserRepository userRepository,
			RefreshTokenCookieProperties refreshTokenCookieProperties,
			@Value("${task-management.websocket.ticket.expiration-seconds:60}") long expirationSeconds
	) {
		if (expirationSeconds <= 0) {
			throw new IllegalArgumentException("WebSocket ticket expiration must be greater than zero.");
		}
		this.currentUserService = currentUserService;
		this.userRepository = userRepository;
		this.refreshTokenCookieProperties = refreshTokenCookieProperties;
		this.expirationSeconds = expirationSeconds;
	}

	public WebSocketTicketResponse issueTicket() {
		UUID userId = currentUserService.getCurrentUserId();
		if (!userRepository.existsByIdAndActiveTrue(userId)) {
			throw new TaskManagementException(CommonErrorCode.UNAUTHORIZED);
		}

		String rawTicket = generateRawTicket();
		Instant expiresAt = Instant.now().plusSeconds(expirationSeconds);
		tickets.put(hashTicket(rawTicket), new WebSocketTicket(userId, expiresAt));
		return new WebSocketTicketResponse(rawTicket, expiresAt);
	}

	public Optional<UUID> authenticateAndConsume(String rawTicket, String origin) {
		if (!isAllowedOrigin(origin) || rawTicket == null || rawTicket.isBlank()) {
			return Optional.empty();
		}

		String ticketHash = hashTicket(rawTicket);
		WebSocketTicket ticket = tickets.get(ticketHash);
		if (ticket == null) {
			return Optional.empty();
		}

		if (!ticket.expiresAt().isAfter(Instant.now())) {
			tickets.remove(ticketHash, ticket);
			return Optional.empty();
		}

		if (!userRepository.existsByIdAndActiveTrue(ticket.userId())) {
			tickets.remove(ticketHash, ticket);
			return Optional.empty();
		}

		return tickets.remove(ticketHash, ticket) ? Optional.of(ticket.userId()) : Optional.empty();
	}

	@Scheduled(fixedDelayString = "${task-management.websocket.ticket.cleanup-interval-ms:60000}")
	public void removeExpiredTickets() {
		Instant now = Instant.now();
		tickets.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
	}

	private String generateRawTicket() {
		byte[] ticketBytes = new byte[TICKET_BYTE_LENGTH];
		secureRandom.nextBytes(ticketBytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(ticketBytes);
	}

	private String hashTicket(String rawTicket) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			return Base64.getUrlEncoder().withoutPadding().encodeToString(
				digest.digest(rawTicket.getBytes(StandardCharsets.UTF_8))
			);
		}
		catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available.", exception);
		}
	}

	private boolean isAllowedOrigin(String origin) {
		return origin != null && refreshTokenCookieProperties.getAllowedOrigins().contains(origin);
	}

	private record WebSocketTicket(UUID userId, Instant expiresAt) {
	}
}
