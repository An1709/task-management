package com.annguyentien.task_management.common.config;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
public class SqlServerConnectionVerifier implements InitializingBean {

	private static final Logger log = LoggerFactory.getLogger(SqlServerConnectionVerifier.class);

	private final DataSource dataSource;
	private final Environment environment;

	public SqlServerConnectionVerifier(DataSource dataSource, Environment environment) {
		this.dataSource = dataSource;
		this.environment = environment;
	}

	@Override
	public void afterPropertiesSet() {
		try (Connection connection = dataSource.getConnection()) {
			DatabaseMetaData metaData = connection.getMetaData();
			log.info("SQL Server connection verified.");
			log.info("Database product: {}", metaData.getDatabaseProductName());
			log.info("Database version: {}", metaData.getDatabaseProductVersion());
			log.info("Hibernate ddl-auto={}",
					environment.getProperty("spring.jpa.hibernate.ddl-auto", "update"));
		} catch (SQLException ex) {
			log.error("SQL Server connection verification failed. Check that SQL Server is reachable and database settings are valid.");
			throw new IllegalStateException("SQL Server connection verification failed.");
		}
	}
}
