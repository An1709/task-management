package com.annguyentien.task_management.project.service;

import java.util.UUID;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;

import com.annguyentien.task_management.common.exception.ResourceErrorDetails;
import com.annguyentien.task_management.common.exception.TaskManagementException;
import com.annguyentien.task_management.project.entity.Project;
import com.annguyentien.task_management.project.error.ProjectErrorCode;
import com.annguyentien.task_management.project.repository.ProjectRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProjectAccessService {

	private final ProjectRepository projectRepository;

	@Transactional(readOnly = true)
	public Project findActiveProject(UUID projectId) {
		return projectRepository.findByIdAndDeletedAtIsNull(projectId)
				.orElseThrow(() -> new TaskManagementException(ProjectErrorCode.PROJECT_NOT_FOUND, new ResourceErrorDetails("PROJECT")));
	}

	@Transactional
	public Project findActiveProjectForUpdate(UUID projectId) {
		return projectRepository.findByIdAndDeletedAtIsNullForUpdate(projectId)
				.orElseThrow(() -> new TaskManagementException(ProjectErrorCode.PROJECT_NOT_FOUND, new ResourceErrorDetails("PROJECT")));
	}
}
