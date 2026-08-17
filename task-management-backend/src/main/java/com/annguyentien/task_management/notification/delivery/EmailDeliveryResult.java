package com.annguyentien.task_management.notification.delivery;

public record EmailDeliveryResult(
        boolean successful,
        boolean retryable,
        String failureMessage
) {

    public static EmailDeliveryResult sent() {
        return new EmailDeliveryResult(true, false, null);
    }

    public static EmailDeliveryResult retryableFailure(String message) {
        return new EmailDeliveryResult(false, true, message);
    }

    public static EmailDeliveryResult terminalFailure(String message) {
        return new EmailDeliveryResult(false, false, message);
    }
}
