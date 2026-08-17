package com.annguyentien.task_management.auth.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.annguyentien.task_management.auth.dto.request.LoginRequest;
import com.annguyentien.task_management.auth.dto.request.RegisterRequest;
import com.annguyentien.task_management.auth.dto.response.LoginResponse;
import com.annguyentien.task_management.auth.dto.response.TokenResponse;
import com.annguyentien.task_management.auth.service.AuthTokenIssue;
import com.annguyentien.task_management.auth.service.AuthService;
import com.annguyentien.task_management.auth.service.RefreshTokenCookieService;
import com.annguyentien.task_management.common.response.ApiResponse;
import com.annguyentien.task_management.user.dto.response.UserResponse;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/auth")
public class AuthController {

	private final AuthService authService;
	private final RefreshTokenCookieService refreshTokenCookieService;

	public AuthController(AuthService authService, RefreshTokenCookieService refreshTokenCookieService) {
		this.authService = authService;
		this.refreshTokenCookieService = refreshTokenCookieService;
	}

	@PostMapping("/register")
	public ResponseEntity<ApiResponse<UserResponse>> register(@RequestBody RegisterRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.body(ApiResponse.success("Account created.", authService.register(request)));
	}

	@PostMapping("/login")
	public ResponseEntity<ApiResponse<LoginResponse>> login(@RequestBody LoginRequest request) {
		AuthTokenIssue<LoginResponse> tokenIssue = authService.login(request);
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, refreshTokenCookieService.create(tokenIssue.getRefreshToken()).toString())
				.body(ApiResponse.success("Login successful.", tokenIssue.getResponse()));
	}

	@PostMapping("/refresh")
	public ResponseEntity<ApiResponse<TokenResponse>> refresh(HttpServletRequest request) {
		AuthTokenIssue<TokenResponse> tokenIssue = authService.refresh(refreshTokenCookieService.read(request));
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, refreshTokenCookieService.create(tokenIssue.getRefreshToken()).toString())
				.body(ApiResponse.success("Token refreshed.", tokenIssue.getResponse()));
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request) {
		authService.logout(refreshTokenCookieService.read(request));
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, refreshTokenCookieService.clear().toString())
				.build();
	}
}
