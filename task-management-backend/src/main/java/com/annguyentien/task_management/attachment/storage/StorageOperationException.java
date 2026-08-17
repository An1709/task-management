package com.annguyentien.task_management.attachment.storage;

public class StorageOperationException extends RuntimeException {

	public StorageOperationException(String message) {
		super(message);
	}

	public StorageOperationException(String message, Throwable cause) {
		super(message, cause);
	}
}
