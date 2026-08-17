package com.annguyentien.task_management.notification.error;

import com.annguyentien.task_management.common.error.ErrorCategory;
import com.annguyentien.task_management.common.error.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

@Getter
public enum NotificationErrorCode implements ErrorCode {
    NOTIFICATION_RECIPIENT_INVALID(
            1900,
            "Notification recipient is invalid.",
            HttpStatus.UNPROCESSABLE_ENTITY,
            ErrorCategory.BUSINESS_RULE
    ),
    NOTIFICATION_NOT_FOUND(1901, "Notification was not found.", HttpStatus.NOT_FOUND, ErrorCategory.NOT_FOUND),
    EMAIL_DELIVERY_FAILED(1902, "Email delivery failed.", HttpStatus.BAD_GATEWAY, ErrorCategory.SERVER);

    private final int code;
    private final String message;
    private final HttpStatusCode httpStatusCode;
    private final ErrorCategory category;

    NotificationErrorCode(int code, String message, HttpStatusCode httpStatusCode, ErrorCategory category) {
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
