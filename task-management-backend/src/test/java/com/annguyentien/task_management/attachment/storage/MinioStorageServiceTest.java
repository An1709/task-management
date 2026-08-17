package com.annguyentien.task_management.attachment.storage;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;

import org.junit.jupiter.api.Test;

class MinioStorageServiceTest {

	@Test
	void missingConfigurationIsReportedAsStorageUnavailable() {
		MinioStorageProperties properties = new MinioStorageProperties();
		properties.setEndpoint("http://localhost:9000");
		properties.setBucket("taskflow-attachments");

		MinioStorageService storageService = new MinioStorageService(properties);

		assertThatThrownBy(() -> storageService.upload(
				"tasks/example.pdf", new ByteArrayInputStream(new byte[0]), 0L, "application/pdf"
		))
				.isInstanceOf(StorageUnavailableException.class)
				.hasMessage("Object storage is not configured.");
	}

	@Test
	void unreachableEndpointIsReportedAsStorageUnavailable() {
		MinioStorageProperties properties = new MinioStorageProperties();
		properties.setEndpoint("http://127.0.0.1:1");
		properties.setAccessKey("local-access");
		properties.setSecretKey("local-secret");
		properties.setBucket("taskflow-attachments");

		MinioStorageService storageService = new MinioStorageService(properties);

		assertThatThrownBy(() -> storageService.upload(
				"tasks/example.pdf", new ByteArrayInputStream(new byte[0]), 0L, "application/pdf"
		))
				.isInstanceOf(StorageUnavailableException.class)
				.hasMessage("Object storage upload failed.");
	}
}
