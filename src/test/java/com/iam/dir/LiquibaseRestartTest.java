package com.iam.dir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import liquibase.integration.spring.SpringLiquibase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Regression test: on a restart, Liquibase must find its history where it left it. With a DB user named like the
 * "directory" schema, Postgres' default search_path ("$user", public) used to send Liquibase to a fresh, empty history
 * in the "directory" schema, so it re-ran the changesets and failed on tables that already existed.
 */
@SpringBootTest(properties = "iam.dir.service-key=" + DirectoryApiIntegrationTest.KEY)
@Import(TestcontainersConfiguration.class)
class LiquibaseRestartTest {

	@Autowired
	SpringLiquibase liquibase;

	@Autowired
	JdbcClient jdbc;

	@Test
	void secondStartupReusesTheExistingHistory() {
		// The application context already ran Liquibase once; running it again simulates a pod restart.
		assertThatCode(liquibase::afterPropertiesSet).doesNotThrowAnyException();

		assertThat(trackingTablesIn("directory")).isZero();
		assertThat(trackingTablesIn("public")).isEqualTo(2);
		assertThat(jdbc.sql("SELECT count(*) FROM public.databasechangelog").query(Long.class).single())
			.isEqualTo(4);
	}

	private long trackingTablesIn(String schema) {
		return jdbc.sql("""
				SELECT count(*) FROM information_schema.tables
				WHERE table_schema = ? AND table_name IN ('databasechangelog', 'databasechangeloglock')
				""").param(schema).query(Long.class).single();
	}

}
