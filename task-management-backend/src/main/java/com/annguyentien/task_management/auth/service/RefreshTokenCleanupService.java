package com.annguyentien.task_management.auth.service;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.auth.config.RefreshTokenCleanupProperties;
import com.annguyentien.task_management.auth.repository.RefreshTokenRepository;

@Service
public class RefreshTokenCleanupService {

	private static final Logger LOGGER = LoggerFactory.getLogger(RefreshTokenCleanupService.class);

	private final RefreshTokenRepository refreshTokenRepository;
	private final RefreshTokenCleanupProperties cleanupProperties;
	private final AtomicBoolean cleanupRunning = new AtomicBoolean();

	public RefreshTokenCleanupService(
			RefreshTokenRepository refreshTokenRepository,
			RefreshTokenCleanupProperties cleanupProperties
	) {
		this.refreshTokenRepository = refreshTokenRepository;
		this.cleanupProperties = cleanupProperties;
	}

	@Scheduled(cron = "${task-management.security.refresh-token-cleanup.cron}")
	@Transactional
	public void runScheduledCleanup() {
		if (!cleanupProperties.isEnabled()) {
			return;
		}
		if (!cleanupRunning.compareAndSet(false, true)) {
			LOGGER.info("Refresh-token cleanup skipped because another local execution is running.");
			return;
		}

		try {
			LOGGER.info("Refresh-token cleanup started.");
			int deletedRows = deleteExpiredRefreshTokens();
			LOGGER.info("Refresh-token cleanup completed: deleted {} row(s).", deletedRows);
		}
		finally {
			cleanupRunning.set(false);
		}
	}

	@Transactional
	public int deleteExpiredRefreshTokens() {
		Instant cutoff = Instant.now().minus(cleanupProperties.getRetention());
		return refreshTokenRepository.deleteExpiredBefore(cutoff, cleanupProperties.getBatchSize());
	}
}
