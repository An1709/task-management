package com.annguyentien.task_management.attachment.service;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import com.annguyentien.task_management.attachment.config.AttachmentCleanupProperties;
import com.annguyentien.task_management.attachment.config.AttachmentCleanupWorkerConfiguration;
import com.annguyentien.task_management.attachment.service.AttachmentCleanupTransactionService.CleanupWorkItem;
import com.annguyentien.task_management.attachment.storage.StorageService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class AttachmentCleanupWorker {

	private static final Logger LOGGER = LoggerFactory.getLogger(AttachmentCleanupWorker.class);

	private final AttachmentCleanupTransactionService transactionService;
	private final AttachmentCleanupProperties properties;
	private final StorageService storageService;

	@Async(AttachmentCleanupWorkerConfiguration.EXECUTOR_NAME)
	public void requestProcessing() {
		if (!properties.isEnabled()) {
			return;
		}

		List<CleanupWorkItem> workItems;
		try {
			workItems = transactionService.claimDue(Instant.now());
		}
		catch (RuntimeException exception) {
			LOGGER.error("Attachment storage cleanup claim failed.", exception);
			return;
		}

		for (CleanupWorkItem workItem : workItems) {
			process(workItem);
		}
	}

	private void process(CleanupWorkItem workItem) {
		try {
			storageService.delete(workItem.storedFilename());
		}
		catch (RuntimeException exception) {
			LOGGER.error(
					"Attachment storage cleanup failed for Attachment {}.",
					workItem.attachmentId(),
					exception
			);
			persistFailure(workItem, exception);
			return;
		}

		try {
			transactionService.markSucceeded(workItem.attachmentId(), Instant.now());
		}
		catch (RuntimeException exception) {
			LOGGER.error(
					"Attachment storage cleanup succeeded but result persistence failed for Attachment {}. "
							+ "The claim lease will make it eligible for idempotent reconciliation.",
					workItem.attachmentId(),
					exception
			);
		}
	}

	private void persistFailure(CleanupWorkItem workItem, RuntimeException failure) {
		String error = "Storage cleanup failed (" + failure.getClass().getSimpleName() + ").";
		try {
			transactionService.markFailed(workItem.attachmentId(), Instant.now(), error);
		}
		catch (RuntimeException persistenceFailure) {
			LOGGER.error(
					"Attachment storage cleanup failure could not be persisted for Attachment {}. "
							+ "The claim lease will make it eligible again.",
					workItem.attachmentId(),
					persistenceFailure
			);
		}
	}
}
