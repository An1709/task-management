package com.annguyentien.task_management.project.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TransferProjectOwnershipRequest(
		@JsonProperty("new_owner_id") String newOwnerId
) {
}
