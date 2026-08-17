package com.annguyentien.task_management.notification.validation;

import com.annguyentien.task_management.common.validation.ValidationCode;
import lombok.Getter;

@Getter
public enum NotificationValidationCode implements ValidationCode {
    INVALID_EMAIL_NOTIFICATION_STATUS("Email notification status is invalid.");

    private final String message;

    NotificationValidationCode(String message) {
        this.message = message;
    }

    @Override
    public String getKey() {
        return name();
    }
}
