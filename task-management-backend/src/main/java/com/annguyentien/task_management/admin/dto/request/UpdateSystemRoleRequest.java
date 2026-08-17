package com.annguyentien.task_management.admin.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UpdateSystemRoleRequest(
		@JsonProperty("system_role")
		String systemRole
) {
}
