package com.salob.api_gateway.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Gateway-generated errors (route not found, connect/timeout, unexpected) are
 * returned as RFC 9457 {@link ProblemDetail}s. Boot keeps its default handler
 * as the fallback; downstream ProblemDetail responses are proxied through and
 * do not reach this handler.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ProblemDetailErrorWebExceptionHandler implements WebExceptionHandler {

	private final ProblemDetailResponseWriter writer;

	public ProblemDetailErrorWebExceptionHandler(ProblemDetailResponseWriter writer) {
		this.writer = writer;
	}

	@Override
	public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
		if (exchange.getResponse().isCommitted()) {
			return Mono.error(ex);
		}

		HttpStatusCode status = resolveStatus(ex);
		String detail = resolveDetail(ex, status);
		if (status.value() >= 500) {
			log.error("Gateway error on {} ({}): {}", exchange.getRequest().getPath(), status.value(), ex.toString(),
					ex);
		}
		return writer.write(exchange, status, detail);
	}

	private HttpStatusCode resolveStatus(Throwable ex) {
		Throwable current = ex;
		while (current != null) {
			if (current instanceof ResponseStatusException rse) {
				return rse.getStatusCode();
			}
			if (current instanceof ErrorResponseException ere) {
				return ere.getStatusCode();
			}
			String name = current.getClass().getSimpleName();
			if (name.contains("TimeoutException")) {
				return HttpStatus.GATEWAY_TIMEOUT;
			}
			if (name.contains("PrematureCloseException") || name.contains("UnknownHostException")) {
				return HttpStatus.BAD_GATEWAY;
			}
			if (name.contains("ConnectException") || name.contains("NoRouteToHostException")) {
				return HttpStatus.SERVICE_UNAVAILABLE;
			}
			current = current.getCause();
		}
		return HttpStatus.INTERNAL_SERVER_ERROR;
	}

	private String resolveDetail(Throwable ex, HttpStatusCode status) {
		// Never echo internal reasons for 5xx; only 4xx messages are client-safe.
		if (status.value() >= 500) {
			return ProblemDetailResponseWriter.detailFor(status);
		}
		if (ex instanceof ResponseStatusException rse && rse.getReason() != null && !rse.getReason().isBlank()) {
			return rse.getReason();
		}
		return ProblemDetailResponseWriter.detailFor(status);
	}
}
