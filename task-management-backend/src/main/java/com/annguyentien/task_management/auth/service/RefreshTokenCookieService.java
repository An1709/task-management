package com.annguyentien.task_management.auth.service;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.web.util.WebUtils;

import com.annguyentien.task_management.auth.config.RefreshTokenCookieProperties;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

@Service
public class RefreshTokenCookieService {

	private final RefreshTokenCookieProperties cookieProperties;
	private final long refreshTokenExpirationSeconds;

	public RefreshTokenCookieService(
			RefreshTokenCookieProperties cookieProperties,
			@Value("${task-management.security.refresh-token-expiration-seconds:604800}") long refreshTokenExpirationSeconds
	) {
		this.cookieProperties = cookieProperties;
		this.refreshTokenExpirationSeconds = refreshTokenExpirationSeconds;
	}

	public ResponseCookie create(String rawRefreshToken) {
		return cookie(rawRefreshToken, Duration.ofSeconds(refreshTokenExpirationSeconds));
	}

	public ResponseCookie clear() {
		return cookie("", Duration.ZERO);
	}

	public String read(HttpServletRequest request) {
		Cookie cookie = WebUtils.getCookie(request, cookieProperties.getName());
		return cookie == null ? null : cookie.getValue();
	}

	public boolean hasCookie(HttpServletRequest request) {
		return WebUtils.getCookie(request, cookieProperties.getName()) != null;
	}

	private ResponseCookie cookie(String value, Duration maxAge) {
		ResponseCookie.ResponseCookieBuilder builder = ResponseCookie.from(cookieProperties.getName(), value)
				.httpOnly(true)
				.secure(cookieProperties.isSecure())
				.sameSite(cookieProperties.getSameSite())
				.path(cookieProperties.getPath())
				.maxAge(maxAge);
		if (cookieProperties.getDomain() != null && !cookieProperties.getDomain().isBlank()) {
			builder.domain(cookieProperties.getDomain());
		}
		return builder.build();
	}
}
