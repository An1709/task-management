package com.annguyentien.task_management.admin.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateUserStatusRequest(
		@JsonProperty("is_active")
		Boolean active
) {
}
