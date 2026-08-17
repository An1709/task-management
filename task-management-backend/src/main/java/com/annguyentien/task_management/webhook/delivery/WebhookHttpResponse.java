package com.annguyentien.task_management.webhook.delivery;

public record WebhookHttpResponse(Integer statusCode, String responseBody, String failureMessage) {

	public boolean isSuccessful() {
		return failureMessage == null && statusCode != null && statusCode >= 200 && statusCode < 300;
	}

	public boolean isRetryableFailure() {
		return !isSuccessful() && isRetryableStatus(statusCode);
	}

	public static boolean isRetryableStatus(Integer statusCode) {
		return statusCode == null
				|| statusCode == 408
				|| statusCode == 429
				|| (statusCode >= 500 && statusCode < 600);
	}
}
