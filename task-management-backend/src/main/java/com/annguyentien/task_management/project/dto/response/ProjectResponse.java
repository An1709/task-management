package com.annguyentien.task_management.project.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ProjectResponse(
		UUID id,
		String name,
		String description,
		@JsonProperty("owner_id")
		UUID ownerId,
		@JsonProperty("created_at")
		Instant createdAt,
		@JsonProperty("updated_at")
		Instant updatedAt,
		@JsonProperty("deleted_at")
		Instant deletedAt
) {
}
