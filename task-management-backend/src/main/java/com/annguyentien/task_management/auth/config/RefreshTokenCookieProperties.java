package com.annguyentien.task_management.auth.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

@Component
@ConfigurationProperties(prefix = "task-management.security.refresh-cookie")
public class RefreshTokenCookieProperties implements EnvironmentAware {

	private String name;
	private boolean secure;
	private String sameSite;
	private String path;
	private String domain;
	private List<String> allowedOrigins = new ArrayList<>();
	private Environment environment;

	@PostConstruct
	void validate() {
		if (name == null || name.isBlank() || path == null || path.isBlank()) {
			throw new IllegalStateException("Refresh cookie name and path must be configured.");
		}
		if (allowedOrigins.isEmpty() || allowedOrigins.stream().anyMatch(origin -> origin == null || origin.isBlank() || origin.contains("*"))) {
			throw new IllegalStateException("Refresh cookie allowed origins must be explicit and must not contain wildcards.");
		}
		if (!List.of("Strict", "Lax", "None").contains(sameSite)) {
			throw new IllegalStateException("Refresh cookie SameSite must be Strict, Lax, or None.");
		}
		if (!secure && !environment.matchesProfiles("local")) {
			throw new IllegalStateException("The refresh cookie may be insecure only in the local profile.");
		}
	}

	@Override
	public void setEnvironment(Environment environment) {
		this.environment = environment;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public boolean isSecure() {
		return secure;
	}

	public void setSecure(boolean secure) {
		this.secure = secure;
	}

	public String getSameSite() {
		return sameSite;
	}

	public void setSameSite(String sameSite) {
		this.sameSite = sameSite;
	}

	public String getPath() {
		return path;
	}

	public void setPath(String path) {
		this.path = path;
	}

	public String getDomain() {
		return domain;
	}

	public void setDomain(String domain) {
		this.domain = domain;
	}

	public List<String> getAllowedOrigins() {
		return List.copyOf(allowedOrigins);
	}

	public void setAllowedOrigins(List<String> allowedOrigins) {
		this.allowedOrigins = allowedOrigins == null ? new ArrayList<>() : new ArrayList<>(allowedOrigins);
	}
}
