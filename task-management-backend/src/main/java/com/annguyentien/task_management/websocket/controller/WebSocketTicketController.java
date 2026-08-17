package com.annguyentien.task_management.websocket.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.websocket.dto.response.WebSocketTicketResponse;
import com.annguyentien.task_management.websocket.service.WebSocketTicketService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/realtime")
@RequiredArgsConstructor
public class WebSocketTicketController {

	private final WebSocketTicketService webSocketTicketService;

	@PostMapping("/ticket")
	public ResponseEntity<ApiResponse<WebSocketTicketResponse>> issueTicket() {
		return ResponseEntity.ok(ApiResponse.success(
				"WebSocket ticket issued.",
				webSocketTicketService.issueTicket()
		));
	}
}
