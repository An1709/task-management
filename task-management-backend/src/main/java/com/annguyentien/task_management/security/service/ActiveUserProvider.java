package com.annguyentien.task_management.security.service;

import java.util.UUID;

public interface ActiveUserProvider {

	boolean isActive(UUID userId);
}
