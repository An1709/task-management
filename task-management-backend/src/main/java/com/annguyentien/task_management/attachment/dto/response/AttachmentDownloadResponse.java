package com.annguyentien.task_management.attachment.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record AttachmentDownloadResponse(
		@JsonProperty("download_url") String downloadUrl,
		AttachmentResponse attachment
) {
}
