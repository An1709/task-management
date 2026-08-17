package com.annguyentien.task_management.notification.config;

import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Properties;
import java.util.concurrent.ThreadPoolExecutor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.util.StringUtils;

@Configuration
@ConditionalOnProperty(
        prefix = "task-management.notification.email",
        name = "enabled",
        havingValue = "true"
)
public class EmailDeliveryConfiguration {

    public static final String EXECUTOR_NAME = "emailDeliveryExecutor";

    @Bean
    public JavaMailSender taskflowJavaMailSender(EmailDeliveryProperties properties) {
        validate(properties);
        EmailDeliveryProperties.Smtp smtp = properties.getSmtp();
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
        sender.setProtocol("smtp");
        sender.setHost(smtp.getHost().trim());
        sender.setPort(smtp.getPort());
        if (StringUtils.hasText(smtp.getUsername())) {
            sender.setUsername(smtp.getUsername());
        }
        if (StringUtils.hasText(smtp.getPassword())) {
            sender.setPassword(smtp.getPassword());
        }

        Properties mailProperties = sender.getJavaMailProperties();
        mailProperties.setProperty("mail.smtp.auth", Boolean.toString(smtp.isAuthenticationEnabled()));
        mailProperties.setProperty("mail.smtp.starttls.enable", Boolean.toString(smtp.isStartTlsEnabled()));
        mailProperties.setProperty("mail.smtp.starttls.required", Boolean.toString(smtp.isStartTlsRequired()));
        mailProperties.setProperty("mail.smtp.connectiontimeout", timeoutMillis(smtp.getConnectionTimeout()));
        mailProperties.setProperty("mail.smtp.timeout", timeoutMillis(smtp.getReadTimeout()));
        mailProperties.setProperty("mail.smtp.writetimeout", timeoutMillis(smtp.getWriteTimeout()));
        return sender;
    }

    @Bean(name = EXECUTOR_NAME)
    public ThreadPoolTaskExecutor emailDeliveryExecutor(EmailDeliveryProperties properties) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(properties.getWorkerQueueCapacity());
        executor.setThreadNamePrefix("email-delivery-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        return executor;
    }

    private void validate(EmailDeliveryProperties properties) {
        EmailDeliveryProperties.Smtp smtp = properties.getSmtp();
        if (!StringUtils.hasText(properties.getFromAddress())) {
            throw invalidConfiguration("TASKFLOW_EMAIL_FROM_ADDRESS is required when email delivery is enabled.");
        }
        validateAddress(properties.getFromAddress());
        if (!StringUtils.hasText(smtp.getHost())) {
            throw invalidConfiguration("TASKFLOW_EMAIL_SMTP_HOST is required when email delivery is enabled.");
        }
        if (smtp.getPort() < 1 || smtp.getPort() > 65535) {
            throw invalidConfiguration("TASKFLOW_EMAIL_SMTP_PORT must be between 1 and 65535.");
        }
        if (smtp.isAuthenticationEnabled()
                && (!StringUtils.hasText(smtp.getUsername()) || !StringUtils.hasText(smtp.getPassword()))) {
            throw invalidConfiguration(
                    "SMTP username and password are required when email authentication is enabled."
            );
        }
        if (properties.getMaxAttempts() < 1
                || properties.getWorkerBatchSize() < 1
                || properties.getWorkerQueueCapacity() < 1) {
            throw invalidConfiguration("Email worker limits must be positive.");
        }
        validatePositiveDuration(properties.getRetryDelay(), "retry delay");
        validatePositiveDuration(properties.getMaxRetryDelay(), "maximum retry delay");
        validatePositiveDuration(properties.getClaimLease(), "claim lease");
        validatePositiveDuration(smtp.getConnectionTimeout(), "SMTP connection timeout");
        validatePositiveDuration(smtp.getReadTimeout(), "SMTP read timeout");
        validatePositiveDuration(smtp.getWriteTimeout(), "SMTP write timeout");
    }

    private void validateAddress(String value) {
        try {
            InternetAddress address = new InternetAddress(value, true);
            address.validate();
            if (!value.equalsIgnoreCase(address.getAddress())) {
                throw new AddressException();
            }
        }
        catch (AddressException exception) {
            throw invalidConfiguration("TASKFLOW_EMAIL_FROM_ADDRESS must be a valid email address.");
        }
    }

    private void validatePositiveDuration(Duration duration, String name) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            throw invalidConfiguration("Email " + name + " must be positive.");
        }
    }

    private String timeoutMillis(Duration duration) {
        return Long.toString(duration.toMillis());
    }

    private IllegalStateException invalidConfiguration(String message) {
        return new IllegalStateException("TaskFlow email delivery configuration is invalid: " + message);
    }
}
