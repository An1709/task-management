package com.annguyentien.task_management.webhook.validation;

import com.annguyentien.task_management.common.validation.ValidationCode;

import lombok.Getter;

@Getter
public enum WebhookValidationCode implements ValidationCode {
    INVALID_WEBHOOK_PROVIDER("Webhook provider must be SLACK."),
    WEBHOOK_URL_INVALID("Webhook URL must be a valid HTTPS URL."),
    SLACK_WEBHOOK_URL_INVALID("Webhook URL must be a valid Slack incoming webhook URL."),
    INVALID_WEBHOOK_EVENT_TYPE("Webhook event type must be TASK_DONE or NEW_COMMENT."),
    INVALID_WEBHOOK_EVENT_STATUS("Webhook event status must be PENDING, PROCESSED, or FAILED."),
    SECRET_TOKEN_NOT_SUPPORTED("Webhook secret tokens are not supported.");

    private final String message;

    WebhookValidationCode(String message) {
        this.message = message;
    }

    @Override
    public String getKey() {
        return name();
    }
}
