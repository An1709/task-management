package com.annguyentien.task_management.security.service;

import java.util.UUID;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import com.annguyentien.task_management.common.error.CommonErrorCode;
import com.annguyentien.task_management.common.exception.TaskManagementException;

@Service
public class CurrentUserService {

	public UUID getCurrentUserId() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()) {
			throw new TaskManagementException(CommonErrorCode.UNAUTHORIZED);
		}

		try {
			return UUID.fromString(authentication.getName());
		}
		catch (IllegalArgumentException exception) {
			throw new TaskManagementException(CommonErrorCode.UNAUTHORIZED);
		}
	}
}
