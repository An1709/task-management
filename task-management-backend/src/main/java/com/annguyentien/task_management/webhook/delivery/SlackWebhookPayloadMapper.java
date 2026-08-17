package com.annguyentien.task_management.webhook.delivery;

import java.util.Map;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.webhook.entity.WebhookEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class SlackWebhookPayloadMapper {

	private static final int MAX_COMMENT_PREVIEW_LENGTH = 500;
	private static final int MAX_TASK_TITLE_LENGTH = 200;

	private final ObjectMapper objectMapper;

	public String toPayload(WebhookEvent event) {
		JsonNode domainPayload = readDomainPayload(event.getPayload());
		String text = switch (event.getEventType()) {
			case TASK_DONE -> taskDoneText(domainPayload);
			case NEW_COMMENT -> newCommentText(domainPayload);
		};
		try {
			return objectMapper.writeValueAsString(Map.of("text", text));
		}
		catch (JsonProcessingException exception) {
			throw new IllegalStateException("Slack payload could not be serialized.", exception);
		}
	}

	private JsonNode readDomainPayload(String payload) {
		if (payload == null || payload.isBlank()) {
			return MissingNode.getInstance();
		}
		try {
			return objectMapper.readTree(payload);
		}
		catch (JsonProcessingException exception) {
			return MissingNode.getInstance();
		}
	}

	private String taskDoneText(JsonNode payload) {
		String taskTitle = textValue(payload, "task_title");
		return taskTitle == null
				? "Task completed."
				: "Task completed: " + truncate(taskTitle, MAX_TASK_TITLE_LENGTH);
	}

	private String newCommentText(JsonNode payload) {
		String taskId = textValue(payload, "task_id");
		String content = textValue(payload, "content");
		String taskReference = taskId == null ? "a task" : "task " + taskId;
		if (content == null || content.isBlank()) {
			return "New comment on " + taskReference + ".";
		}
		return "New comment on " + taskReference + ": " + truncate(content, MAX_COMMENT_PREVIEW_LENGTH);
	}

	private String textValue(JsonNode payload, String fieldName) {
		JsonNode value = payload.path(fieldName);
		if (value.isMissingNode() || value.isNull() || !value.isTextual() || value.asText().isBlank()) {
			return null;
		}
		return value.asText();
	}

	private String truncate(String value, int maxLength) {
		return value.length() <= maxLength ? value : value.substring(0, maxLength) + "…";
	}
}
