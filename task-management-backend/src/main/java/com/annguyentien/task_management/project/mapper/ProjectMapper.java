package com.annguyentien.task_management.project.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.annguyentien.task_management.project.dto.response.ProjectResponse;
import com.annguyentien.task_management.project.entity.Project;

@Component
public class ProjectMapper {

	public ProjectResponse toResponse(Project project, UUID ownerId) {
		return new ProjectResponse(
				project.getId(),
				project.getName(),
				project.getDescription(),
				ownerId,
				project.getCreatedAt(),
				project.getUpdatedAt(),
				project.getDeletedAt()
		);
	}
}
