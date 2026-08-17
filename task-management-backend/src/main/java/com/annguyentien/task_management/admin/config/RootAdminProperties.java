package com.annguyentien.task_management.admin.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "task-management.admin.root")
public class RootAdminProperties {

	private boolean enabled;
	private String email;
	private String password;
	private String fullName;
}
