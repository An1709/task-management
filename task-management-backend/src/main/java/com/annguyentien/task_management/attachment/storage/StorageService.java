package com.annguyentien.task_management.attachment.storage;

import java.io.InputStream;

public interface StorageService {

	StoredObject upload(String objectName, InputStream inputStream, long size, String contentType);

	String createDownloadUrl(String objectName);

	void delete(String objectName);
}
