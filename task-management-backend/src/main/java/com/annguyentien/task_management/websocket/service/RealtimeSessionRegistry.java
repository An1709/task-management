package com.annguyentien.task_management.websocket.service;

import java.util.UUID;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.TextMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class RealtimeSessionRegistry {
	private static final Logger LOGGER = LoggerFactory.getLogger(RealtimeSessionRegistry.class);

	private final ConcurrentMap<UUID, ConcurrentMap<UUID, ConcurrentMap<String, WebSocketSession>>> projectSessions =
			new ConcurrentHashMap<>();
	private final ConcurrentMap<String, Registration> registrations = new ConcurrentHashMap<>();
	private final ConcurrentMap<UUID, ConcurrentMap<String, WebSocketSession>> userSessions =
			new ConcurrentHashMap<>();

	public synchronized void register(UUID projectId, UUID userId, WebSocketSession session) {
		Registration previous = registrations.remove(session.getId());
		if (previous != null) {
			remove(previous, session.getId());
		}

		projectSessions
				.computeIfAbsent(projectId, ignored -> new ConcurrentHashMap<>())
				.computeIfAbsent(userId, ignored -> new ConcurrentHashMap<>())
				.put(session.getId(), session);
		userSessions
				.computeIfAbsent(userId, ignored -> new ConcurrentHashMap<>())
				.put(session.getId(), session);
		registrations.put(session.getId(), new Registration(projectId, userId));
	}

	public Set<UUID> registeredUserIds(UUID projectId) {
		ConcurrentMap<UUID, ConcurrentMap<String, WebSocketSession>> projectUsers = projectSessions.get(projectId);
		return projectUsers == null ? Set.of() : Set.copyOf(projectUsers.keySet());
	}

	public void sendToProject(UUID projectId, Set<UUID> authorizedUserIds, String message) {
		ConcurrentMap<UUID, ConcurrentMap<String, WebSocketSession>> projectUsers = projectSessions.get(projectId);
		if (projectUsers == null || authorizedUserIds == null || authorizedUserIds.isEmpty()) {
			return;
		}
		authorizedUserIds.forEach(userId -> sendToSessions(projectUsers.get(userId), message));
	}

	public void sendToUser(UUID userId, String message) {
		sendToSessions(userSessions.get(userId), message);
	}

	public synchronized void unregister(WebSocketSession session) {
		Registration registration = registrations.remove(session.getId());
		if (registration != null) {
			remove(registration, session.getId());
		}
	}

	private void remove(Registration registration, String sessionId) {
		ConcurrentMap<UUID, ConcurrentMap<String, WebSocketSession>> projectUsers =
				projectSessions.get(registration.projectId());
		if (projectUsers != null) {
			ConcurrentMap<String, WebSocketSession> projectUserSessions = projectUsers.get(registration.userId());
			if (projectUserSessions != null) {
				projectUserSessions.remove(sessionId);
				if (projectUserSessions.isEmpty()) {
					projectUsers.remove(registration.userId(), projectUserSessions);
				}
			}
			if (projectUsers.isEmpty()) {
				projectSessions.remove(registration.projectId(), projectUsers);
			}
		}

		ConcurrentMap<String, WebSocketSession> allUserSessions = userSessions.get(registration.userId());
		if (allUserSessions != null) {
			allUserSessions.remove(sessionId);
			if (allUserSessions.isEmpty()) {
				userSessions.remove(registration.userId(), allUserSessions);
			}
		}
	}

	private void sendToSessions(ConcurrentMap<String, WebSocketSession> sessions, String message) {
		if (sessions == null) {
			return;
		}
		List.copyOf(sessions.values()).forEach(session -> send(session, message));
	}

	private void send(WebSocketSession session, String message) {
		try {
			synchronized (session) {
				if (!session.isOpen()) {
					unregister(session);
					return;
				}
				session.sendMessage(new TextMessage(message));
			}
		}
		catch (IOException | RuntimeException exception) {
			unregister(session);
			LOGGER.warn("Removed unusable realtime session {} after send failure.", session.getId());
			try {
				if (session.isOpen()) {
					session.close();
				}
			}
			catch (IOException ignored) {
				// The session is already removed from the registry.
			}
		}
	}

	private record Registration(UUID projectId, UUID userId) {
	}
}
