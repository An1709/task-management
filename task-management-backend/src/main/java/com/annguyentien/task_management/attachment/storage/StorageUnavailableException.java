package com.annguyentien.task_management.attachment.storage;

/**
 * Indicates that the configured object-storage service cannot currently be used.
 * The message is intentionally safe for API clients and must not contain credentials
 * or transport details.
 */
public class StorageUnavailableException extends StorageOperationException {

	public StorageUnavailableException(String message) {
		super(message);
	}

	public StorageUnavailableException(String message, Throwable cause) {
		super(message, cause);
	}
}
