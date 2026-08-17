package com.annguyentien.task_management.webhook.delivery;

import java.io.IOException;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class WebhookHttpClient {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final int MAX_RESPONSE_BODY_LENGTH = 4_000;

    private final OkHttpClient client;

    public WebhookHttpResponse postJson(String webhookUrl, String payload) {
        Request request = new Request.Builder()
                .url(webhookUrl)
                .post(RequestBody.create(payload, JSON))
                .build();
        try (Response response = client.newCall(request).execute()) {
            String body = response.body() == null ? null : response.body().string();
            return new WebhookHttpResponse(response.code(), truncate(body), null);
        }
        catch (IOException exception) {
            return new WebhookHttpResponse(null, null, "Webhook endpoint could not be reached.");
        }
        catch (RuntimeException exception) {
            return new WebhookHttpResponse(null, null, "Webhook delivery could not be completed.");
        }
    }

    private String truncate(String body) {
        if (body == null || body.length() <= MAX_RESPONSE_BODY_LENGTH) {
            return body;
        }
        return body.substring(0, MAX_RESPONSE_BODY_LENGTH);
    }
}
