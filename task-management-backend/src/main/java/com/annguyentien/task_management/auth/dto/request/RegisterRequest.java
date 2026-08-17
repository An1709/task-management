package com.annguyentien.task_management.auth.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record RegisterRequest(
		String email,
		String password,
		@JsonProperty("full_name")
		String fullName
) {
}
