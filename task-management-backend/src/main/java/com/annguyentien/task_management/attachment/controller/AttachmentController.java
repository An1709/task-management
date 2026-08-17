package com.annguyentien.task_management.attachment.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.annguyentien.task_management.attachment.dto.response.AttachmentDownloadResponse;
import com.annguyentien.task_management.attachment.dto.response.AttachmentResponse;
import com.annguyentien.task_management.attachment.service.AttachmentService;
import com.annguyentien.task_management.common.response.ApiResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class AttachmentController {

	private final AttachmentService attachmentService;

	@PostMapping(path = "/tasks/{task_id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<ApiResponse<AttachmentResponse>> uploadAttachment(
			@PathVariable("task_id") String taskId,
			@RequestPart(name = "file", required = false) MultipartFile file
	) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("Attachment uploaded.", attachmentService.uploadAttachment(taskId, file)));
	}

	@GetMapping("/tasks/{task_id}/attachments")
	public ResponseEntity<ApiResponse<List<AttachmentResponse>>> getTaskAttachments(
			@PathVariable("task_id") String taskId
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Attachments returned.",
				attachmentService.getTaskAttachments(taskId)
		));
	}

	@GetMapping("/attachments/{attachment_id}/download")
	public ResponseEntity<ApiResponse<AttachmentDownloadResponse>> getAttachmentDownload(
			@PathVariable("attachment_id") String attachmentId
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Download URL returned.",
				attachmentService.getDownload(attachmentId)
		));
	}

	@DeleteMapping("/attachments/{attachment_id}")
	public ResponseEntity<ApiResponse<Void>> deleteAttachment(
			@PathVariable("attachment_id") String attachmentId
	) {
		attachmentService.deleteAttachment(attachmentId);
		return ResponseEntity.ok(ApiResponse.success("Attachment deleted.", null));
	}
}
