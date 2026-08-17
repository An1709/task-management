package com.annguyentien.task_management.webhook.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;

import lombok.Getter;

@Getter
public enum WebhookErrorCode implements ErrorCode {
    WEBHOOK_SUBSCRIPTION_ALREADY_EXISTS(1900, "A webhook subscription already exists for this provider and event type.", HttpStatus.CONFLICT, ErrorCategory.CONFLICT),
    WEBHOOK_RETRY_NOT_ALLOWED(1901, "Only failed webhook deliveries that are ready for retry can be retried.", HttpStatus.FORBIDDEN, ErrorCategory.AUTHORIZATION),
    WEBHOOK_DELIVERY_FAILED(1902, "Webhook delivery failed.", HttpStatus.BAD_GATEWAY, ErrorCategory.SERVER);

    private final int code;
    private final String message;
    private final HttpStatusCode httpStatusCode;
    private final ErrorCategory category;

    WebhookErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
        this.code = code;
        this.message = message;
        this.httpStatusCode = httpStatusCode;
        this.category = category;
    }

    @Override
    public String getKey() {
        return name();
    }
}
