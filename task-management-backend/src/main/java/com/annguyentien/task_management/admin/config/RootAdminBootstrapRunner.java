package com.annguyentien.task_management.admin.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.annguyentien.task_management.admin.service.RootAdminBootstrapService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class RootAdminBootstrapRunner implements ApplicationRunner {

	private final RootAdminBootstrapService rootAdminBootstrapService;

	@Override
	public void run(ApplicationArguments arguments) {
		rootAdminBootstrapService.bootstrap();
	}
}
