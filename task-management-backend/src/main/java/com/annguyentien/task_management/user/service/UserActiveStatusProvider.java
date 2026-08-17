package com.annguyentien.task_management.user.service;

import java.util.UUID;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.annguyentien.task_management.security.service.ActiveUserProvider;
import com.annguyentien.task_management.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class UserActiveStatusProvider implements ActiveUserProvider {

	private final UserRepository userRepository;

	@Override
	@Transactional(readOnly = true)
	public boolean isActive(UUID userId) {
		return userRepository.existsByIdAndActiveTrue(userId);
	}
}
