package com.annguyentien.task_management.admin.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ResetUserPasswordRequest(
		@JsonProperty(value = "new_password", access = JsonProperty.Access.WRITE_ONLY)
		String newPassword
) {
}
