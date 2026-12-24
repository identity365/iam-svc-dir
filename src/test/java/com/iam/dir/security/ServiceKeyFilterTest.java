package com.iam.dir.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class ServiceKeyFilterTest {

	private static final String KEY = "s3cret-key-s3cret-key-s3cret-key-1234";

	private final ServiceKeyFilter filter = new ServiceKeyFilter(KEY);

	@Test
	void acceptsTheExactKey() {
		assertThat(filter.isAuthorized("Bearer " + KEY)).isTrue();
		assertThat(filter.isAuthorized("bearer " + KEY)).isTrue();
	}

	@Test
	void rejectsMissingWrongOrMalformedHeaders() {
		assertThat(filter.isAuthorized(null)).isFalse();
		assertThat(filter.isAuthorized("")).isFalse();
		assertThat(filter.isAuthorized("Bearer ")).isFalse();
		assertThat(filter.isAuthorized(KEY)).isFalse();
		assertThat(filter.isAuthorized("Basic " + KEY)).isFalse();
		assertThat(filter.isAuthorized("Bearer " + KEY + "x")).isFalse();
		assertThat(filter.isAuthorized("Bearer " + KEY.substring(1))).isFalse();
	}

	@Test
	void writes401AndStopsTheChain() throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		filter.doFilter(new MockHttpServletRequest("GET", "/internal/v1/users/x"), response, chain);

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getHeader("WWW-Authenticate")).isEqualTo("Bearer");
		assertThat(response.getContentAsString()).isEqualTo("{\"error\":\"unauthorized\"}");
		assertThat(chain.getRequest()).isNull();
	}

	@Test
	void passesAuthorizedRequestsThrough() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/internal/v1/users/x");
		request.addHeader("Authorization", "Bearer " + KEY);
		MockFilterChain chain = new MockFilterChain();

		filter.doFilter(request, new MockHttpServletResponse(), chain);

		assertThat(chain.getRequest()).isSameAs(request);
	}

}
