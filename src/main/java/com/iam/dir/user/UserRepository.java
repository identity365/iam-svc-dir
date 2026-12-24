package com.iam.dir.user;

import com.iam.dir.user.model.UserLookup;
import com.iam.dir.user.model.UserProfile;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * SQL for directory.users. A user is "active" only when both the user and their tenant are active;
 * that rule is computed here so callers (the IdP) never need to know it.
 */
@Repository
public class UserRepository {

	private static final String ACTIVE = "(u.status = 'active' AND t.status = 'active') AS active";

	private final JdbcClient jdbc;

	public UserRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	public void insert(UUID id, UUID tenantId, String email, String displayName) {
		jdbc.sql("""
				INSERT INTO directory.users (id, tenant_id, user_name, email, display_name)
				VALUES (:id, :tenantId, :email, :email, :displayName)
				""")
			.param("id", id)
			.param("tenantId", tenantId)
			.param("email", email)
			.param("displayName", displayName)
			.update();
	}

	/** Case-insensitive: the parameter is cast to CITEXT so the CITEXT equality operator is used, not text equality. */
	public Optional<UserLookup> findByUserName(String userName) {
		return jdbc.sql("""
				SELECT u.id AS user_id, u.tenant_id, %s
				FROM directory.users u
				JOIN directory.tenants t ON t.id = u.tenant_id
				WHERE u.user_name = CAST(:userName AS citext)
				""".formatted(ACTIVE))
			.param("userName", userName)
			.query(UserLookup.class)
			.optional();
	}

	public Optional<UserProfile> findProfile(UUID id) {
		return jdbc.sql("""
				SELECT u.id AS user_id, u.tenant_id, u.email::text AS email, u.display_name, %s,
				       t.name AS tenant_name, t.status AS tenant_status
				FROM directory.users u
				JOIN directory.tenants t ON t.id = u.tenant_id
				WHERE u.id = :id
				""".formatted(ACTIVE))
			.param("id", id)
			.query(UserProfile.class)
			.optional();
	}

	/** Returns false when no user has this id. Repeating the call is harmless. */
	public boolean deactivate(UUID id) {
		int updated = jdbc.sql("""
				UPDATE directory.users
				SET status = 'deactivated', updated_at = now()
				WHERE id = :id
				""")
			.param("id", id)
			.update();
		return updated == 1;
	}

}
