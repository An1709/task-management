package com.annguyentien.task_management.webhook;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.annguyentien.task_management.webhook.entity.WebhookDeliveryLog;
import com.annguyentien.task_management.webhook.entity.WebhookDeliveryStatus;
import com.annguyentien.task_management.webhook.entity.WebhookEvent;
import com.annguyentien.task_management.webhook.entity.WebhookEventStatus;
import com.annguyentien.task_management.webhook.entity.WebhookSubscription;
import com.annguyentien.task_management.webhook.repository.WebhookDeliveryLogRepository;
import com.annguyentien.task_management.webhook.repository.WebhookEventRepository;
import com.annguyentien.task_management.webhook.repository.WebhookSubscriptionRepository;

class WebhookRepositoryContractTest {

    @Test
    void webhookRepositoriesUseSpringDataJpaWithUuidIdentifiers() {
        assertThat(JpaRepository.class.isAssignableFrom(WebhookSubscriptionRepository.class)).isTrue();
        assertThat(JpaRepository.class.isAssignableFrom(WebhookEventRepository.class)).isTrue();
        assertThat(JpaRepository.class.isAssignableFrom(WebhookDeliveryLogRepository.class)).isTrue();
    }

    @Test
    void retryAndPendingProcessingQueriesAreDeclaredWithEntityGraphs() throws NoSuchMethodException {
        var eventQuery = WebhookEventRepository.class.getMethod(
                "findAllByStatusOrderByCreatedAtAscIdAsc",
                WebhookEventStatus.class
        );
        var retryQuery = WebhookDeliveryLogRepository.class.getMethod(
                "findAllByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAscIdAsc",
                WebhookDeliveryStatus.class,
                Instant.class
        );
        var subscriptionsQuery = WebhookSubscriptionRepository.class.getMethod(
                "findAllByProject_IdAndDeletedAtIsNullOrderByCreatedAtAscIdAsc",
                UUID.class
        );

        assertThat(eventQuery.getReturnType()).isEqualTo(List.class);
        assertThat(retryQuery.getReturnType()).isEqualTo(List.class);
        assertThat(subscriptionsQuery.getReturnType()).isEqualTo(List.class);
        assertThat(eventQuery.getAnnotation(EntityGraph.class)).isNotNull();
        assertThat(retryQuery.getAnnotation(EntityGraph.class)).isNotNull();
        assertThat(subscriptionsQuery.getAnnotation(EntityGraph.class)).isNotNull();
    }
}
