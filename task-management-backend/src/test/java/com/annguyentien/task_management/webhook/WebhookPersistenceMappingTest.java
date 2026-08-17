package com.annguyentien.task_management.webhook;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.annguyentien.task_management.webhook.entity.WebhookDeliveryLog;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryStatus;
import com.annguyentien.task_management.webhook.entity.WebhookEvent;
import com.annguyentien.task_management.webhook.entity.WebhookEventStatus;
import com.annguyentien.task_management.webhook.entity.WebhookEventType;
import com.annguyentien.task_management.webhook.entity.WebhookProvider;
import com.annguyentien.task_management.webhook.entity.WebhookSubscription;

import jakarta.persistence.Column;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

class WebhookPersistenceMappingTest {

    @Test
    void webhookEntitiesMapToTheApprovedTablesAndColumns() {
        assertThat(tableName(WebhookSubscription.class)).isEqualTo("webhook_subscriptions");
        assertThat(tableName(WebhookEvent.class)).isEqualTo("webhook_events");
        assertThat(tableName(WebhookDeliveryLog.class)).isEqualTo("webhook_delivery_logs");

        assertThat(columnName(WebhookSubscription.class, "webhookUrl")).isEqualTo("webhook_url");
        assertThat(columnName(WebhookSubscription.class, "active")).isEqualTo("is_active");
        assertThat(columnName(WebhookSubscription.class, "deletedAt")).isEqualTo("deleted_at");
        assertThat(joinColumnName(WebhookSubscription.class, "project")).isEqualTo("project_id");
        assertThat(joinColumnName(WebhookSubscription.class, "createdBy")).isEqualTo("created_by");

        assertThat(columnName(WebhookEvent.class, "eventType")).isEqualTo("event_type");
        assertThat(columnName(WebhookEvent.class, "processedAt")).isEqualTo("processed_at");
        assertThat(joinColumnName(WebhookEvent.class, "project")).isEqualTo("project_id");

        assertThat(joinColumnName(WebhookDeliveryLog.class, "webhookEvent")).isEqualTo("webhook_event_id");
        assertThat(joinColumnName(WebhookDeliveryLog.class, "webhookSubscription"))
                .isEqualTo("webhook_subscription_id");
        assertThat(columnName(WebhookDeliveryLog.class, "requestPayload")).isEqualTo("request_payload");
        assertThat(columnName(WebhookDeliveryLog.class, "responseStatus")).isEqualTo("response_status");
        assertThat(columnName(WebhookDeliveryLog.class, "nextRetryAt")).isEqualTo("next_retry_at");
    }

    @Test
    void webhookEnumsContainOnlyApprovedValues() {
        assertThat(enumNames(WebhookProvider.class)).containsExactly("SLACK");
        assertThat(enumNames(WebhookEventType.class)).containsExactly("TASK_DONE", "NEW_COMMENT");
        assertThat(enumNames(WebhookEventStatus.class)).containsExactly("PENDING", "PROCESSED", "FAILED");
        assertThat(enumNames(WebhookDeliveryStatus.class)).containsExactly("PENDING", "SUCCESS", "FAILED");
    }

    @Test
    void webhookEntitiesExposeRetryAndProcessingIndexesWithoutSecretToken() {
        assertThat(Arrays.stream(WebhookEvent.class.getAnnotation(Table.class).indexes())
                .map(index -> index.columnList())
                .toList())
                .contains("status, created_at");
        assertThat(Arrays.stream(WebhookDeliveryLog.class.getAnnotation(Table.class).indexes())
                .map(index -> index.columnList())
                .toList())
                .contains("status, next_retry_at");
        assertThat(Arrays.stream(WebhookSubscription.class.getDeclaredFields())
                .map(Field::getName)
                .toList())
                .doesNotContain("secretToken");
    }

    private String tableName(Class<?> type) {
        return type.getAnnotation(Table.class).name();
    }

    private String columnName(Class<?> type, String fieldName) {
        return field(type, fieldName).getAnnotation(Column.class).name();
    }

    private String joinColumnName(Class<?> type, String fieldName) {
        return field(type, fieldName).getAnnotation(JoinColumn.class).name();
    }

    private Field field(Class<?> type, String fieldName) {
        try {
            return type.getDeclaredField(fieldName);
        }
        catch (NoSuchFieldException exception) {
            throw new AssertionError(exception);
        }
    }

    private String[] enumNames(Class<? extends Enum<?>> enumType) {
        return Arrays.stream(enumType.getEnumConstants()).map(Enum::name).toArray(String[]::new);
    }
}
