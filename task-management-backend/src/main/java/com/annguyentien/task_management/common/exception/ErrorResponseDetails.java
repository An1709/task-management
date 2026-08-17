package com.annguyentien.task_management.common.exception;

import java.util.Map;

public sealed interface ErrorResponseDetails permits AuthorizationErrorDetails, ResourceErrorDetails, TaskStatusTransitionDetails, TaskVersionConflictDetails {

	Map<String, Object> toResponseDetails();
}
