package com.salob.api_gateway.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

class ProblemDetailErrorWebExceptionHandlerTest {

	private final ProblemDetailErrorWebExceptionHandler handler = new ProblemDetailErrorWebExceptionHandler(
			new ProblemDetailResponseWriter(new ObjectMapper()));

	@Test
	void responseStatusException_returnsProblemDetail() {
		MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/missing"));
		handler.handle(exchange, new ResponseStatusException(HttpStatus.NOT_FOUND, "No route found")).block();

		assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(exchange.getResponse().getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
		String body = exchange.getResponse().getBodyAsString().block();
		assertThat(body).contains("\"type\":\"https://salob.local/problems/not-found\"");
		assertThat(body).contains("\"status\":404");
		assertThat(body).contains("\"instance\":\"/missing\"");
	}

	@Test
	void unexpectedError_doesNotLeakMessage() {
		MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/boom"));
		handler.handle(exchange, new IllegalStateException("secret api key")).block();

		assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
		String body = exchange.getResponse().getBodyAsString().block();
		assertThat(body).contains("An unexpected error occurred");
		assertThat(body).doesNotContain("secret");
	}

	@Test
	void timeoutMapsTo504WithoutLeakingReason() {
		MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/slow"));
		handler.handle(exchange, new RuntimeException(new java.util.concurrent.TimeoutException("PT5S"))).block();

		assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
		String body = exchange.getResponse().getBodyAsString().block();
		assertThat(body).contains("https://salob.local/problems/gateway-timeout");
		assertThat(body).contains("Upstream service timed out");
		assertThat(body).doesNotContain("PT5S");
	}

	@Test
	void connectFailureMapsTo503() {
		MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/down"));
		handler.handle(exchange, new RuntimeException(new java.net.ConnectException("refused"))).block();

		assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
		String body = exchange.getResponse().getBodyAsString().block();
		assertThat(body).contains("https://salob.local/problems/service-unavailable");
	}

	@Test
	void security401And403AreProblemDetail() {
		ProblemDetailSecurityHandler security = new ProblemDetailSecurityHandler(
				new ProblemDetailResponseWriter(new ObjectMapper()));

		MockServerWebExchange unauthorized = MockServerWebExchange.from(MockServerHttpRequest.get("/private"));
		security.commence(unauthorized,
				new org.springframework.security.authentication.InsufficientAuthenticationException("no token"))
				.block();
		assertThat(unauthorized.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
		assertThat(unauthorized.getResponse().getBodyAsString().block())
				.contains("https://salob.local/problems/unauthorized");

		MockServerWebExchange forbidden = MockServerWebExchange.from(MockServerHttpRequest.get("/admin"));
		security.handle(forbidden, new org.springframework.security.access.AccessDeniedException("no role")).block();
		assertThat(forbidden.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
		assertThat(forbidden.getResponse().getBodyAsString().block())
				.contains("https://salob.local/problems/forbidden");
	}
}
