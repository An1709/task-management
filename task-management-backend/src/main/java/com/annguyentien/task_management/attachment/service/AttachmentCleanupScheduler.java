package com.annguyentien.task_management.attachment.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class AttachmentCleanupScheduler {

	private static final Logger LOGGER = LoggerFactory.getLogger(AttachmentCleanupScheduler.class);

	private final AttachmentCleanupWorker attachmentCleanupWorker;

	@Scheduled(fixedDelayString = "${task-management.attachment.cleanup.worker-interval-ms:5000}")
	public void schedulePendingWork() {
		try {
			attachmentCleanupWorker.requestProcessing();
		}
		catch (TaskRejectedException exception) {
			LOGGER.debug("Attachment cleanup worker is busy; durable work remains queued.");
		}
	}
}
