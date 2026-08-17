package com.annguyentien.task_management.attachment.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.attachment.config.AttachmentCleanupProperties;
import com.annguyentien.task_management.attachment.entity.Attachment;
import com.annguyentien.task_management.attachment.repository.AttachmentRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AttachmentCleanupTransactionService {

	private static final int MAX_ERROR_LENGTH = 500;

	private final AttachmentRepository attachmentRepository;
	private final AttachmentCleanupProperties properties;

	@Transactional
	public List<CleanupWorkItem> claimDue(Instant now) {
		Instant staleBefore = now.minus(properties.getClaimLease());
		List<Attachment> claimed = attachmentRepository.findDueStorageCleanupForUpdate(
				now,
				staleBefore,
				PageRequest.of(0, Math.max(1, properties.getBatchSize()))
		);
		claimed.forEach(attachment -> attachment.setStorageCleanupClaimedAt(now));
		attachmentRepository.saveAllAndFlush(claimed);
		return claimed.stream()
				.map(attachment -> new CleanupWorkItem(attachment.getId(), attachment.getStoredFilename()))
				.toList();
	}

	@Transactional
	public void markSucceeded(UUID attachmentId, Instant completedAt) {
		attachmentRepository.findByIdForStorageCleanupUpdate(attachmentId).ifPresent(attachment -> {
			if (attachment.getStorageDeletedAt() != null) {
				return;
			}
			attachment.setStorageDeletedAt(completedAt);
			attachment.setStorageCleanupNextAttemptAt(null);
			attachment.setStorageCleanupClaimedAt(null);
			attachment.setStorageCleanupError(null);
		});
	}

	@Transactional
	public void markFailed(UUID attachmentId, Instant failedAt, String error) {
		attachmentRepository.findByIdForStorageCleanupUpdate(attachmentId).ifPresent(attachment -> {
			if (attachment.getStorageDeletedAt() != null) {
				return;
			}
			int attemptCount = attachment.getStorageCleanupAttemptCount() + 1;
			attachment.setStorageCleanupAttemptCount(attemptCount);
			attachment.setStorageCleanupNextAttemptAt(failedAt.plus(retryDelay(attemptCount)));
			attachment.setStorageCleanupClaimedAt(null);
			attachment.setStorageCleanupError(truncate(error));
		});
	}

	private Duration retryDelay(int attemptCount) {
		Duration delay = properties.getRetryDelay();
		Duration maximum = properties.getMaxRetryDelay();
		for (int attempt = 1; attempt < attemptCount && delay.compareTo(maximum) < 0; attempt++) {
			if (delay.compareTo(maximum.dividedBy(2)) > 0) {
				return maximum;
			}
			delay = delay.multipliedBy(2);
		}
		return delay.compareTo(maximum) > 0 ? maximum : delay;
	}

	private String truncate(String value) {
		if (value == null || value.isBlank()) {
			return "Storage cleanup failed.";
		}
		return value.length() <= MAX_ERROR_LENGTH ? value : value.substring(0, MAX_ERROR_LENGTH);
	}

	public record CleanupWorkItem(UUID attachmentId, String storedFilename) {
	}
}
