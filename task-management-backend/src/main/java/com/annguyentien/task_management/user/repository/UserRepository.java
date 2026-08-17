package com.annguyentien.task_management.user.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.JpaRepository;

import com.annguyentien.task_management.user.entity.User;
import com.annguyentien.task_management.user.entity.SystemRole;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

	boolean existsByIdAndActiveTrue(UUID id);

	List<User> findAllByRootAdminTrue();

	long countBySystemRoleAndActiveTrue(SystemRole systemRole);

}
