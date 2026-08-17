package com.annguyentien.task_management.security.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "task-management.security.rate-limit")
public class UserRateLimitProperties {

	private Duration idleTimeout = Duration.ofMinutes(10);
}
