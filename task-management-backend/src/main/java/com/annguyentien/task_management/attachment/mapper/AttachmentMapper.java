package com.annguyentien.task_management.attachment.mapper;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.attachment.dto.response.AttachmentResponse;
import com.annguyentien.task_management.attachment.entity.Attachment;

@Component
public class AttachmentMapper {

	public AttachmentResponse toResponse(Attachment attachment) {
		return new AttachmentResponse(
				attachment.getId(),
				attachment.getTask().getId(),
				attachment.getUploadedBy().getId(),
				attachment.getOriginalFilename(),
				attachment.getStoredFilename(),
				attachment.getFileUrl(),
				attachment.getFileSize(),
				attachment.getContentType(),
				attachment.getStorageProvider(),
				attachment.getCreatedAt(),
				attachment.getDeletedAt()
		);
	}
}
