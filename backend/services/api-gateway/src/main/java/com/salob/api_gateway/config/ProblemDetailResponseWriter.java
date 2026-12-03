package com.salob.api_gateway.config;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import org.slf4j.MDC;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Serializes an RFC 9457 problem to the response. Shared by the gateway error
 * handler and the Spring Security entry point/denied handler.
 */
@Component
public class ProblemDetailResponseWriter {

	private final ObjectMapper objectMapper;

	public ProblemDetailResponseWriter(ObjectMapper objectMapper) {
		this.objectMapper = objectMapper;
	}

	public Mono<Void> write(ServerWebExchange exchange, HttpStatusCode status, String detail) {
		if (exchange.getResponse().isCommitted()) {
			return Mono.empty();
		}

		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
		ProblemTypes.Type type = ProblemTypes.forStatus(status);
		problem.setType(type.uri());
		problem.setTitle(type.title());
		try {
			problem.setInstance(URI.create(exchange.getRequest().getPath().value()));
		} catch (IllegalArgumentException ignored) {
			// leave instance unset when the path is not a valid URI reference
		}
		String traceId = MDC.get("traceId");
		if (traceId != null && !traceId.isBlank()) {
			problem.setProperty("traceId", traceId);
		}

		exchange.getResponse().setStatusCode(status);
		exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
		try {
			byte[] bytes = objectMapper.writeValueAsBytes(problem);
			DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(bytes);
			return exchange.getResponse().writeWith(Mono.just(buffer));
		} catch (JacksonException e) {
			return writeFallback(exchange, status, type, detail);
		}
	}

	private Mono<Void> writeFallback(ServerWebExchange exchange, HttpStatusCode status, ProblemTypes.Type type,
			String detail) {
		String escaped = detail.replace("\\", "\\\\").replace("\"", "\\\"");
		String body = "{\"type\":\"" + type.uri() + "\",\"title\":\"" + type.title() + "\",\"status\":" + status.value()
				+ ",\"detail\":\"" + escaped + "\"}";
		DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
		return exchange.getResponse().writeWith(Mono.just(buffer));
	}

	public static String detailFor(HttpStatusCode status) {
		return switch (status.value()) {
			case 502 -> "Upstream service returned an invalid response";
			case 503 -> "Upstream service unavailable";
			case 504 -> "Upstream service timed out";
			case 500 -> "An unexpected error occurred";
			default -> {
				HttpStatus resolved = HttpStatus.resolve(status.value());
				yield resolved != null ? resolved.getReasonPhrase() : "Error";
			}
		};
	}
}
