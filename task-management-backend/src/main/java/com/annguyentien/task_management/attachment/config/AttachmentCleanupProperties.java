package com.annguyentien.task_management.attachment.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "task-management.attachment.cleanup")
public class AttachmentCleanupProperties {

	private boolean enabled = true;
	private int batchSize = 20;
	private int workerQueueCapacity = 1;
	private Duration retryDelay = Duration.ofMinutes(1);
	private Duration maxRetryDelay = Duration.ofHours(1);
	private Duration claimLease = Duration.ofMinutes(5);
}
