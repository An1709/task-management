package com.annguyentien.task_management.attachment.storage;

import java.io.InputStream;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

import com.annguyentien.task_management.attachment.entity.StorageProvider;

import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.Http.Method;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MinioStorageService implements StorageService {

	private static final int DOWNLOAD_URL_MINUTES = 15;

	private final MinioStorageProperties properties;

	@Override
	public StoredObject upload(String objectName, InputStream inputStream, long size, String contentType) {
		try {
			MinioClient client = client();
			ensureBucket(client);
			client.putObject(PutObjectArgs.builder()
					.bucket(properties.getBucket())
					.object(objectName)
					.stream(inputStream, size, -1L)
					.contentType(contentType)
					.build());
			return new StoredObject(
					objectName,
					"minio://" + properties.getBucket() + "/" + objectName,
					StorageProvider.MINIO
			);
		}
		catch (Exception exception) {
			throw storageFailure("Object storage upload failed.", exception);
		}
	}

	@Override
	public String createDownloadUrl(String objectName) {
		try {
			return client().getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
					.method(Method.GET)
					.bucket(properties.getBucket())
					.object(objectName)
					.expiry(DOWNLOAD_URL_MINUTES, TimeUnit.MINUTES)
					.build());
		}
		catch (Exception exception) {
			throw storageFailure("Object storage download URL creation failed.", exception);
		}
	}

	@Override
	public void delete(String objectName) {
		try {
			client().removeObject(RemoveObjectArgs.builder()
					.bucket(properties.getBucket())
					.object(objectName)
					.build());
		}
		catch (Exception exception) {
			throw storageFailure("Object storage deletion failed.", exception);
		}
	}

	private MinioClient client() {
		if (!properties.isConfigured()) {
			throw new StorageUnavailableException("Object storage is not configured.");
		}
		return MinioClient.builder()
				.endpoint(properties.getEndpoint())
				.credentials(properties.getAccessKey(), properties.getSecretKey())
				.build();
	}

	private void ensureBucket(MinioClient client) throws Exception {
		if (!client.bucketExists(BucketExistsArgs.builder().bucket(properties.getBucket()).build())) {
			client.makeBucket(MakeBucketArgs.builder().bucket(properties.getBucket()).build());
		}
	}

	private StorageOperationException storageFailure(String message, Exception exception) {
		if (exception instanceof StorageOperationException storageException) {
			return storageException;
		}
		if (isUnavailable(exception)) {
			return new StorageUnavailableException(message, exception);
		}
		return new StorageOperationException(message, exception);
	}

	private boolean isUnavailable(Throwable exception) {
		Throwable current = exception;
		while (current != null) {
			if (current instanceof ConnectException
					|| current instanceof NoRouteToHostException
					|| current instanceof SocketTimeoutException
					|| current instanceof UnknownHostException) {
				return true;
			}
			current = current.getCause();
		}
		return false;
	}
}
