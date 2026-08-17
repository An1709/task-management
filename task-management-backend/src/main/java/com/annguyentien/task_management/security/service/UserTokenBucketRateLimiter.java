package com.annguyentien.task_management.security.service;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.annguyentien.task_management.security.config.UserRateLimitProperties;

@Service
public class UserTokenBucketRateLimiter {

	private static final int CAPACITY = 100;
	private static final long REFILL_PERIOD_NANOS = Duration.ofMinutes(1).toNanos();
	private static final long TOKEN_COST_NANOS = REFILL_PERIOD_NANOS / CAPACITY;
	private static final long NANOS_PER_SECOND = TimeUnit.SECONDS.toNanos(1);

	private final ConcurrentHashMap<UUID, UserBucket> buckets = new ConcurrentHashMap<>();
	private final long idleTimeoutNanos;

	public UserTokenBucketRateLimiter(UserRateLimitProperties properties) {
		Duration idleTimeout = properties.getIdleTimeout();
		if (idleTimeout == null || idleTimeout.compareTo(Duration.ofMinutes(1)) < 0) {
			throw new IllegalArgumentException("Rate-limit idle timeout must be at least one minute.");
		}
		this.idleTimeoutNanos = idleTimeout.toNanos();
	}

	public RateLimitDecision tryAcquire(UUID userId) {
		long now = System.nanoTime();
		DecisionHolder holder = new DecisionHolder();
		buckets.compute(userId, (key, existingBucket) -> {
			UserBucket bucket = existingBucket == null ? new UserBucket(now) : existingBucket;
			holder.decision = bucket.tryAcquire(now);
			return bucket;
		});
		return holder.decision;
	}

	@Scheduled(fixedDelayString = "${task-management.security.rate-limit.cleanup-interval-ms:60000}")
	public void removeIdleBuckets() {
		long now = System.nanoTime();
		for (UUID userId : buckets.keySet()) {
			buckets.computeIfPresent(
					userId,
					(key, bucket) -> bucket.isIdle(now, idleTimeoutNanos) ? null : bucket
			);
		}
	}

	public record RateLimitDecision(boolean allowed, long retryAfterSeconds) {
		private static RateLimitDecision acquired() {
			return new RateLimitDecision(true, 0);
		}

		private static RateLimitDecision rejected(long retryAfterNanos) {
			long retryAfterSeconds = Math.max(
					1,
					(retryAfterNanos + NANOS_PER_SECOND - 1) / NANOS_PER_SECOND
			);
			return new RateLimitDecision(false, retryAfterSeconds);
		}
	}

	private static final class UserBucket {

		private long availableRefillNanos = REFILL_PERIOD_NANOS;
		private long lastRefillNanos;
		private long lastAccessNanos;

		private UserBucket(long now) {
			lastRefillNanos = now;
			lastAccessNanos = now;
		}

		private RateLimitDecision tryAcquire(long now) {
			refill(now);
			lastAccessNanos = now;
			if (availableRefillNanos < TOKEN_COST_NANOS) {
				return RateLimitDecision.rejected(TOKEN_COST_NANOS - availableRefillNanos);
			}
			availableRefillNanos -= TOKEN_COST_NANOS;
			return RateLimitDecision.acquired();
		}

		private void refill(long now) {
			long elapsedNanos = now - lastRefillNanos;
			if (elapsedNanos <= 0) {
				return;
			}
			long missingRefillNanos = REFILL_PERIOD_NANOS - availableRefillNanos;
			availableRefillNanos = elapsedNanos >= missingRefillNanos
					? REFILL_PERIOD_NANOS
					: availableRefillNanos + elapsedNanos;
			lastRefillNanos = now;
		}

		private boolean isIdle(long now, long timeoutNanos) {
			return now - lastAccessNanos >= timeoutNanos;
		}
	}

	private static final class DecisionHolder {
		private RateLimitDecision decision;
	}
}
