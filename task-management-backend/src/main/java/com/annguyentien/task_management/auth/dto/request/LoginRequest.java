package com.annguyentien.task_management.auth.dto.request;

public record LoginRequest(
		String email,
		String password
) {
}
