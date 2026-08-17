package com.annguyentien.task_management.auth.dto.response;

import com.annguyentien.task_management.user.dto.response.UserResponse;
import com.fasterxml.jackson.annotation.JsonProperty;

public record LoginResponse(
		@JsonProperty("access_token")
		String accessToken,
		@JsonProperty("token_type")
		String tokenType,
		@JsonProperty("expires_in_seconds")
		long expiresInSeconds,
		UserResponse user
) {
}
