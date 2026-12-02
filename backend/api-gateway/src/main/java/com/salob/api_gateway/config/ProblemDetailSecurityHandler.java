package com.salob.api_gateway.config;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Spring Security writes 401/403 before the WebExceptionHandler chain, so it
 * needs its own ProblemDetail writer.
 */
@Component
public class ProblemDetailSecurityHandler implements ServerAuthenticationEntryPoint, ServerAccessDeniedHandler {

	private final ProblemDetailResponseWriter writer;

	public ProblemDetailSecurityHandler(ProblemDetailResponseWriter writer) {
		this.writer = writer;
	}

	@Override
	public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException ex) {
		return writer.write(exchange, HttpStatus.UNAUTHORIZED, "Authentication required");
	}

	@Override
	public Mono<Void> handle(ServerWebExchange exchange, AccessDeniedException ex) {
		return writer.write(exchange, HttpStatus.FORBIDDEN, "Access denied");
	}
}
