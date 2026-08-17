package com.annguyentien.task_management.attachment.config;

import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import lombok.RequiredArgsConstructor;

@Configuration
@RequiredArgsConstructor
public class AttachmentCleanupWorkerConfiguration {

	public static final String EXECUTOR_NAME = "attachmentCleanupExecutor";

	private final AttachmentCleanupProperties properties;

	@Bean(name = EXECUTOR_NAME)
	public ThreadPoolTaskExecutor attachmentCleanupExecutor() {
		ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(1);
		executor.setMaxPoolSize(1);
		executor.setQueueCapacity(Math.max(1, properties.getWorkerQueueCapacity()));
		executor.setThreadNamePrefix("attachment-cleanup-");
		executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
		return executor;
	}
}
