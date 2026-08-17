package com.annguyentien.task_management.webhook.validation;

import java.net.URI;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.common.exception.TaskManagementException;

@Component
public class SlackWebhookUrlValidator {

    private static final String SLACK_WEBHOOK_HOST = "hooks.slack.com";

    public String validate(String value) {
        URI uri = parse(value);
        if (uri == null || !isHttps(uri)) {
            throw new TaskManagementException("webhook_url", WebhookValidationCode.WEBHOOK_URL_INVALID);
        }
        if (!isSlackIncomingWebhook(uri)) {
            throw new TaskManagementException("webhook_url", WebhookValidationCode.SLACK_WEBHOOK_URL_INVALID);
        }
        return uri.toString();
    }

    public boolean isValid(String value) {
        URI uri = parse(value);
        return uri != null && isHttps(uri) && isSlackIncomingWebhook(uri);
    }

    private URI parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return URI.create(value.trim());
        }
        catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private boolean isHttps(URI uri) {
        return "https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null;
    }

    private boolean isSlackIncomingWebhook(URI uri) {
        return SLACK_WEBHOOK_HOST.equalsIgnoreCase(uri.getHost())
                && uri.getPath().matches("/services/[^/]+/[^/]+/[^/]+/?");
    }
}
