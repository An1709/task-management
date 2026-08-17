package com.annguyentien.task_management.comment.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.annguyentien.task_management.comment.dto.request.CreateCommentRequest;
import com.annguyentien.task_management.comment.dto.request.UpdateCommentRequest;
import com.annguyentien.task_management.comment.dto.response.CommentPageResponse;
import com.annguyentien.task_management.comment.dto.response.CommentResponse;
import com.annguyentien.task_management.comment.service.CommentService;
import com.annguyentien.task_management.common.response.ApiResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class CommentController {

	private final CommentService commentService;

	@PostMapping("/tasks/{task_id}/comments")
	public ResponseEntity<ApiResponse<CommentResponse>> createComment(
			@PathVariable("task_id") String taskId,
			@RequestBody CreateCommentRequest request
	) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("Comment created.", commentService.createComment(taskId, request)));
	}

	@GetMapping("/tasks/{task_id}/comments")
	public ResponseEntity<ApiResponse<CommentPageResponse>> getComments(
			@PathVariable("task_id") String taskId,
			@RequestParam(name = "start_at", required = false) String startAt,
			@RequestParam(name = "max_results", required = false) String maxResults
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Page returned.",
				commentService.getComments(taskId, startAt, maxResults)
		));
	}

	@PutMapping("/comments/{comment_id}")
	public ResponseEntity<ApiResponse<CommentResponse>> updateComment(
			@PathVariable("comment_id") String commentId,
			@RequestBody UpdateCommentRequest request
	) {
		return ResponseEntity.ok(ApiResponse.success(
				"Comment updated.",
				commentService.updateComment(commentId, request)
		));
	}

	@DeleteMapping("/comments/{comment_id}")
	public ResponseEntity<ApiResponse<Void>> deleteComment(@PathVariable("comment_id") String commentId) {
		commentService.deleteComment(commentId);
		return ResponseEntity.ok(ApiResponse.success("Comment deleted.", null));
	}
}
