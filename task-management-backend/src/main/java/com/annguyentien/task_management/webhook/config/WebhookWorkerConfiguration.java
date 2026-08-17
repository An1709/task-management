package com.annguyentien.task_management.webhook.config;

import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import okhttp3.OkHttpClient;

import lombok.RequiredArgsConstructor;

@Configuration
@RequiredArgsConstructor
public class WebhookWorkerConfiguration {

    public static final String EXECUTOR_NAME = "webhookDeliveryExecutor";

    private final WebhookProperties properties;

    @Bean(name = EXECUTOR_NAME)
    public ThreadPoolTaskExecutor webhookDeliveryExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(Math.max(1, properties.getWorkerQueueCapacity()));
        executor.setThreadNamePrefix("webhook-delivery-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        return executor;
    }

	@Bean
	public OkHttpClient webhookOkHttpClient() {
		return new OkHttpClient.Builder()
				.connectTimeout(properties.getConnectTimeout())
				.readTimeout(properties.getReadTimeout())
				.followRedirects(false)
				.followSslRedirects(false)
				.build();
	}
}
