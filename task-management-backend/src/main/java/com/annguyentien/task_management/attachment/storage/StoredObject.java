package com.annguyentien.task_management.attachment.storage;

import com.annguyentien.task_management.attachment.entity.StorageProvider;

public record StoredObject(
		String storedFilename,
		String fileUrl,
		StorageProvider storageProvider
) {
}
