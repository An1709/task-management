package com.annguyentien.task_management.notification.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public record EmailNotificationPageResponse(
        @JsonProperty("start_at")
        int startAt,
        @JsonProperty("max_results")
        int maxResults,
        long total,
        @JsonProperty("is_last")
        boolean last,
        List<EmailNotificationResponse> items
) {
}
