package com.annguyentien.task_management.attachment.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "task-management.storage.minio")
public class MinioStorageProperties {

	private String endpoint;
	private String accessKey;
	private String secretKey;
	private String bucket = "taskflow-attachments";

	public boolean isConfigured() {
		return !isBlank(endpoint)
				&& !isBlank(accessKey)
				&& !isBlank(secretKey)
				&& !isBlank(bucket);
	}

	private boolean isBlank(String value) {
		return value == null || value.isBlank();
	}
}
