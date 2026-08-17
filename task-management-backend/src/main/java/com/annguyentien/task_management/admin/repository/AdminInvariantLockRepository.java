package com.annguyentien.task_management.admin.repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import org.hibernate.Session;
import org.springframework.stereotype.Repository;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;

@Repository
@RequiredArgsConstructor
public class AdminInvariantLockRepository {

	private static final String RESOURCE_NAME = "TaskManagement.AdminInvariant";
	private static final int LOCK_TIMEOUT_MILLISECONDS = 10_000;

	private final EntityManager entityManager;

	public int acquireExclusiveTransactionLock() {
		return entityManager.unwrap(Session.class).doReturningWork(connection -> {
			try (Statement transactionStarter = connection.createStatement()) {
				transactionStarter.executeQuery(
						"SELECT TOP (0) id FROM users WITH (UPDLOCK, HOLDLOCK)"
				).close();
			}
			try (PreparedStatement statement = connection.prepareStatement(
					"""
					SET NOCOUNT ON;
					DECLARE @lock_result int;
					EXEC @lock_result = sys.sp_getapplock
						@Resource = ?,
						@LockMode = 'Exclusive',
						@LockOwner = 'Transaction',
						@LockTimeout = ?;
					SELECT @lock_result;
					"""
			)) {
				statement.setString(1, RESOURCE_NAME);
				statement.setInt(2, LOCK_TIMEOUT_MILLISECONDS);
				try (ResultSet resultSet = statement.executeQuery()) {
					if (!resultSet.next()) {
						return -999;
					}
					return resultSet.getInt(1);
				}
			}
		});
	}
}
