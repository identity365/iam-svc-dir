package com.iam.dir;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

	@Bean
	@ServiceConnection
	PostgreSQLContainer postgresContainer() {
		// Same names as dev and prod: a user called "directory" makes Postgres' "$user" search_path entry
		// resolve to the "directory" schema, which is what broke Liquibase restarts (see LiquibaseRestartTest).
		return new PostgreSQLContainer(DockerImageName.parse("postgres:18-alpine")).withDatabaseName("directory")
			.withUsername("directory")
			.withPassword("directory");
	}

}
