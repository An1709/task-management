package com.annguyentien.task_management.common.error;

import org.springframework.http.HttpStatusCode;

/**
 * Shared contract for top-level application errors.
 *
 * <p>New numeric codes use these reserved ranges:
 * common 1000-1099, auth 1100-1199, user 1200-1299,
 * project 1400-1499, member 1500-1599, task 1700-1799,
 * and comment 1800-1899 once that module is implemented.
 * Existing codes retain their legacy numbers for compatibility.</p>
 */
public interface ErrorCode {

	int getCode();

	String getKey();

	String getMessage();

	HttpStatusCode getHttpStatusCode();

	ErrorCategory getCategory();
}
