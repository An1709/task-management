package com.annguyentien.task_management.admin.mapper;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.admin.dto.response.AdminUserResponse;
import com.annguyentien.task_management.user.entity.User;

@Component
public class AdminUserMapper {

	public AdminUserResponse toResponse(User user) {
		return new AdminUserResponse(
				user.getId(),
				user.getEmail(),
				user.getFullName(),
				user.getAvatarUrl(),
				user.isActive(),
				user.getSystemRole(),
				user.isRootAdmin(),
				user.getCreatedAt(),
				user.getUpdatedAt()
		);
	}
}
