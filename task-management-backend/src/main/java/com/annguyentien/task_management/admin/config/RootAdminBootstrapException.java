package com.annguyentien.task_management.admin.config;

import lombok.Getter;

@Getter
public class RootAdminBootstrapException extends IllegalStateException {

	private final String code;

	public RootAdminBootstrapException(String code, String message) {
		super(code + ": " + message);
		this.code = code;
	}

	public RootAdminBootstrapException(RootAdminConfigurationCode code, String message) {
		this(code.name(), message);
	}
}
