package com.annguyentien.task_management.auth.service;

public final class AuthTokenIssue<T> {

	private final T response;
	private final String refreshToken;

	public AuthTokenIssue(T response, String refreshToken) {
		this.response = response;
		this.refreshToken = refreshToken;
	}

	public T getResponse() {
		return response;
	}

	public String getRefreshToken() {
		return refreshToken;
	}

	@Override
	public String toString() {
		return "AuthTokenIssue[response=" + response + ", refreshToken=<redacted>]";
	}
}
