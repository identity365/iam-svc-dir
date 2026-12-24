package com.iam.dir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** One test per item of the design doc's "Done when" list, plus input validation. Runs against real Postgres. */
@SpringBootTest(properties = "iam.dir.service-key=" + DirectoryApiIntegrationTest.KEY)
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DirectoryApiIntegrationTest {

	static final String KEY = "test-service-key-0123456789abcdef0123456789";

	@Autowired
	MockMvc mvc;

	@Autowired
	JdbcClient jdbc;

	@Nested
	class CreateTenant {

		@Test
		void createsExactlyOneTenantAndOneUser() throws Exception {
			String tenantName = uniqueName();
			String email = uniqueEmail();

			String body = mvc.perform(authed(createTenant(tenantName, email, "Dana Lee")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.tenant_id").isString())
				.andExpect(jsonPath("$.user_id").isString())
				.andReturn()
				.getResponse()
				.getContentAsString();

			UUID tenantId = UUID.fromString(JsonPath.read(body, "$.tenant_id"));
			UUID userId = UUID.fromString(JsonPath.read(body, "$.user_id"));
			assertThat(tenantId.version()).isEqualTo(7);
			assertThat(countTenantsNamed(tenantName)).isEqualTo(1);
			assertThat(jdbc.sql("SELECT count(*) FROM directory.users WHERE tenant_id = ?")
				.param(tenantId)
				.query(Long.class)
				.single()).isEqualTo(1);
			assertThat(jdbc.sql("SELECT tenant_id FROM directory.users WHERE id = ?")
				.param(userId)
				.query(UUID.class)
				.single()).isEqualTo(tenantId);
		}

		@Test
		void sameEmailAgainReturns409AndCreatesNoTenant() throws Exception {
			String email = uniqueEmail();
			mvc.perform(authed(createTenant(uniqueName(), email, "Dana Lee"))).andExpect(status().isCreated());

			String secondTenant = uniqueName();
			mvc.perform(authed(createTenant(secondTenant, email.toUpperCase(), "Someone Else")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.error").value("email_taken"));

			assertThat(countTenantsNamed(secondTenant)).isZero();
		}

		@Test
		void rejectsBadInput() throws Exception {
			mvc.perform(authed(post("/internal/v1/tenants").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"\",\"admin\":{\"email\":\"not-an-email\"}}")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("bad_request"))
				.andExpect(jsonPath("$.details.length()").value(2));

			mvc.perform(authed(post("/internal/v1/tenants").contentType(MediaType.APPLICATION_JSON)
				.content("{\"name\":\"Acme\"}")))
				.andExpect(status().isBadRequest());

			mvc.perform(authed(post("/internal/v1/tenants").contentType(MediaType.APPLICATION_JSON).content("{oops")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.error").value("bad_request"));
		}

	}

	@Nested
	class LookupAndRead {

		@Test
		void lookupIsCaseInsensitive() throws Exception {
			String email = uniqueEmail();
			Created created = createTenantAndUser(email);

			mvc.perform(authed(get("/internal/v1/users").param("user_name", email.toUpperCase())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.user_id").value(created.userId().toString()))
				.andExpect(jsonPath("$.tenant_id").value(created.tenantId().toString()))
				.andExpect(jsonPath("$.active").value(true));
		}

		@Test
		void lookupUnknownEmailReturns404() throws Exception {
			mvc.perform(authed(get("/internal/v1/users").param("user_name", uniqueEmail())))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.error").value("not_found"));
		}

		@Test
		void lookupWithoutUserNameReturns400() throws Exception {
			mvc.perform(authed(get("/internal/v1/users"))).andExpect(status().isBadRequest());
		}

		@Test
		void readReturnsProfileWithTenant() throws Exception {
			String email = uniqueEmail();
			Created created = createTenantAndUser(email);

			mvc.perform(authed(get("/internal/v1/users/{id}", created.userId())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.user_id").value(created.userId().toString()))
				.andExpect(jsonPath("$.tenant_id").value(created.tenantId().toString()))
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.display_name").value("Dana Lee"))
				.andExpect(jsonPath("$.active").value(true))
				.andExpect(jsonPath("$.tenant.name").value(created.tenantName()))
				.andExpect(jsonPath("$.tenant.status").value("active"));
		}

		@Test
		void readUnknownOrMalformedIdIs404Or400() throws Exception {
			mvc.perform(authed(get("/internal/v1/users/{id}", UUID.randomUUID()))).andExpect(status().isNotFound());
			mvc.perform(authed(get("/internal/v1/users/not-a-uuid"))).andExpect(status().isBadRequest());
		}

	}

	@Nested
	class Deactivate {

		@Test
		void afterDeactivateLookupAndReadReturnInactive() throws Exception {
			String email = uniqueEmail();
			Created created = createTenantAndUser(email);

			mvc.perform(authed(post("/internal/v1/users/{id}/deactivate", created.userId())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.user_id").value(created.userId().toString()))
				.andExpect(jsonPath("$.active").value(false));

			mvc.perform(authed(get("/internal/v1/users").param("user_name", email)))
				.andExpect(jsonPath("$.active").value(false));
			mvc.perform(authed(get("/internal/v1/users/{id}", created.userId())))
				.andExpect(jsonPath("$.active").value(false));

			// Deactivating again is harmless.
			mvc.perform(authed(post("/internal/v1/users/{id}/deactivate", created.userId())))
				.andExpect(status().isOk());
		}

		@Test
		void deactivateUnknownUserReturns404() throws Exception {
			mvc.perform(authed(post("/internal/v1/users/{id}/deactivate", UUID.randomUUID())))
				.andExpect(status().isNotFound());
		}

	}

	@Test
	void suspendedTenantMakesEveryUserInactive() throws Exception {
		Created created = createTenantAndUser(uniqueEmail());
		String secondEmail = uniqueEmail();
		UUID secondUser = UUID.randomUUID();
		jdbc.sql("""
				INSERT INTO directory.users (id, tenant_id, user_name, email) VALUES (?, ?, ?, ?)
				""").params(secondUser, created.tenantId(), secondEmail, secondEmail).update();

		jdbc.sql("UPDATE directory.tenants SET status = 'suspended' WHERE id = ?").param(created.tenantId()).update();

		for (UUID userId : new UUID[] { created.userId(), secondUser }) {
			mvc.perform(authed(get("/internal/v1/users/{id}", userId)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.active").value(false))
				.andExpect(jsonPath("$.tenant.status").value("suspended"));
		}
		mvc.perform(authed(get("/internal/v1/users").param("user_name", secondEmail)))
			.andExpect(jsonPath("$.active").value(false));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("allEndpoints")
	void everyEndpointReturns401WithoutTheServiceKey(String name, MockHttpServletRequestBuilder request)
			throws Exception {
		mvc.perform(request)
			.andExpect(status().isUnauthorized())
			.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
			.andExpect(jsonPath("$.error").value("unauthorized"));
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("allEndpoints")
	void everyEndpointReturns401WithAWrongServiceKey(String name, MockHttpServletRequestBuilder request)
			throws Exception {
		mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer wrong-key"))
			.andExpect(status().isUnauthorized());
	}

	static Stream<Arguments> allEndpoints() {
		UUID id = UUID.randomUUID();
		return Stream.of(Arguments.of("create tenant", createTenant("Acme", "a@acme.test", "A")),
				Arguments.of("lookup", get("/internal/v1/users").param("user_name", "a@acme.test")),
				Arguments.of("read", get("/internal/v1/users/{id}", id)),
				Arguments.of("deactivate", post("/internal/v1/users/{id}/deactivate", id)));
	}

	// --- helpers ---

	record Created(UUID tenantId, UUID userId, String tenantName) {
	}

	Created createTenantAndUser(String email) throws Exception {
		String tenantName = uniqueName();
		String body = mvc.perform(authed(createTenant(tenantName, email, "Dana Lee")))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return new Created(UUID.fromString(JsonPath.read(body, "$.tenant_id")),
				UUID.fromString(JsonPath.read(body, "$.user_id")), tenantName);
	}

	static MockHttpServletRequestBuilder createTenant(String name, String email, String adminName) {
		return post("/internal/v1/tenants").contentType(MediaType.APPLICATION_JSON).content("""
				{"name": "%s", "admin": {"email": "%s", "name": "%s"}}
				""".formatted(name, email, adminName));
	}

	static MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder request) {
		return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + KEY);
	}

	long countTenantsNamed(String name) {
		return jdbc.sql("SELECT count(*) FROM directory.tenants WHERE name = ?").param(name).query(Long.class).single();
	}

	static String uniqueName() {
		return "Tenant " + UUID.randomUUID();
	}

	static String uniqueEmail() {
		return "user-" + UUID.randomUUID() + "@example.com";
	}

}
