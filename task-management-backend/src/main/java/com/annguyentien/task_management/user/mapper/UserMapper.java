package com.annguyentien.task_management.user.mapper;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.user.dto.response.UserResponse;
import com.annguyentien.task_management.user.entity.User;

@Component
public class UserMapper {

	public UserResponse toResponse(User user) {
		return new UserResponse(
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
