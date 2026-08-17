package com.annguyentien.task_management.attachment.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.annguyentien.task_management.attachment.entity.StorageProvider;
import com.fasterxml.jackson.annotation.JsonProperty;

public record AttachmentResponse(
		UUID id,
		@JsonProperty("task_id") UUID taskId,
		@JsonProperty("uploaded_by") UUID uploadedBy,
		@JsonProperty("original_filename") String originalFilename,
		@JsonProperty("stored_filename") String storedFilename,
		@JsonProperty("file_url") String fileUrl,
		@JsonProperty("file_size") long fileSize,
		@JsonProperty("content_type") String contentType,
		@JsonProperty("storage_provider") StorageProvider storageProvider,
		@JsonProperty("created_at") Instant createdAt,
		@JsonProperty("deleted_at") Instant deletedAt
) {
}
