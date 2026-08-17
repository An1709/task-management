package com.annguyentien.task_management.webhook.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "task-management.webhook")
public class WebhookProperties {

    private Duration connectTimeout = Duration.ofSeconds(5);
    private Duration readTimeout = Duration.ofSeconds(10);
    private Duration retryDelay = Duration.ofMinutes(1);
    private Duration maxRetryDelay = Duration.ofMinutes(15);
    private Duration claimLease = Duration.ofMinutes(5);
    private int maxAttempts = 5;
    private int workerBatchSize = 20;
    private int workerQueueCapacity = 10;
}
