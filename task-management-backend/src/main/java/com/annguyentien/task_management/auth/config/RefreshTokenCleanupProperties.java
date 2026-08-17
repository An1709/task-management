package com.annguyentien.task_management.auth.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

@Component
@ConfigurationProperties(prefix = "task-management.security.refresh-token-cleanup")
public class RefreshTokenCleanupProperties {

	private boolean enabled = true;
	private Duration retention = Duration.ofDays(30);
	private String cron = "0 15 3 * * *";
	private int batchSize = 500;

	@PostConstruct
	void validate() {
		if (retention == null || retention.isNegative() || retention.isZero()) {
			throw new IllegalStateException("Refresh-token cleanup retention must be positive.");
		}
		if (cron == null || cron.isBlank()) {
			throw new IllegalStateException("Refresh-token cleanup cron must be configured.");
		}
		if (batchSize <= 0) {
			throw new IllegalStateException("Refresh-token cleanup batch size must be positive.");
		}
	}

	public boolean isEnabled() {
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		this.enabled = enabled;
	}

	public Duration getRetention() {
		return retention;
	}

	public void setRetention(Duration retention) {
		this.retention = retention;
	}

	public String getCron() {
		return cron;
	}

	public void setCron(String cron) {
		this.cron = cron;
	}

	public int getBatchSize() {
		return batchSize;
	}

	public void setBatchSize(int batchSize) {
		this.batchSize = batchSize;
	}
}
