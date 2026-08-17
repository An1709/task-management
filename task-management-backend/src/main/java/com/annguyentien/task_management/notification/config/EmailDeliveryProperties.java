package com.annguyentien.task_management.notification.config;

import java.time.Duration;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "task-management.notification.email")
public class EmailDeliveryProperties {

    private boolean enabled;
    private String fromAddress;
    private Duration retryDelay = Duration.ofMinutes(1);
    private Duration maxRetryDelay = Duration.ofMinutes(15);
    private Duration claimLease = Duration.ofMinutes(5);
    private int maxAttempts = 5;
    private int workerBatchSize = 20;
    private int workerQueueCapacity = 10;
    private Smtp smtp = new Smtp();

    @Getter
    @Setter
    public static class Smtp {

        private String host;
        private int port = 587;
        private String username;
        private String password;
        private boolean authenticationEnabled = true;
        private boolean startTlsEnabled = true;
        private boolean startTlsRequired;
        private Duration connectionTimeout = Duration.ofSeconds(5);
        private Duration readTimeout = Duration.ofSeconds(10);
        private Duration writeTimeout = Duration.ofSeconds(10);
    }
}
