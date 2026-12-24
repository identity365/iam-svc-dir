package com.iam.dir.tenant;

import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class TenantRepository {

	private final JdbcClient jdbc;

	public TenantRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public void insert(UUID id, String name) {
		jdbc.sql("INSERT INTO directory.tenants (id, name) VALUES (:id, :name)")
			.param("id", id)
			.param("name", name)
			.update();
	}

}
