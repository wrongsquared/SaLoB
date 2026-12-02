package com.salob.user_service.common.http_exceptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.ExceptionHandlerMethodResolver;
import org.springframework.web.server.ResponseStatusException;

class GlobalHttpExceptionHandlerTest {

	private final GlobalHttpExceptionHandler handler = new GlobalHttpExceptionHandler();

	private WebRequest request(String path) {
		return new ServletWebRequest(new MockHttpServletRequest("GET", path));
	}

	@Test
	void responseStatusException_becomesProblemDetail() {
		ResponseEntity<Object> response = handler.handleResponseStatus(
				new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"), request("/not-found"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
		ProblemDetail body = (ProblemDetail) response.getBody();
		assertThat(body.getType().toString()).isEqualTo("https://salob.local/problems/not-found");
		assertThat(body.getTitle()).isEqualTo("Not Found");
		assertThat(body.getDetail()).isEqualTo("User not found");
		assertThat(body.getInstance().toString()).isEqualTo("/not-found");
	}

	@Test
	void responseStatusException_conflict() {
		ResponseEntity<Object> response = handler.handleResponseStatus(
				new ResponseStatusException(HttpStatus.CONFLICT, "Email or username already exists"),
				request("/conflict"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
		ProblemDetail body = (ProblemDetail) response.getBody();
		assertThat(body.getType().toString()).isEqualTo("https://salob.local/problems/conflict");
	}

	@Test
	void missingHeader() {
		ResponseEntity<Object> response = handler
				.handleMissingHeader(new MissingRequestHeaderException("X-User-Id", null), request("/needs-header"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
		ProblemDetail body = (ProblemDetail) response.getBody();
		assertThat(body.getType().toString()).isEqualTo("https://salob.local/problems/missing-header");
		assertThat(body.getDetail()).isEqualTo("Missing required header: X-User-Id");
	}

	@Test
	void validationError_producesErrorsArray() throws Exception {
		ResponseEntity<Object> response = handler.handleMethodArgumentNotValid(notValid(), new HttpHeaders(),
				HttpStatus.BAD_REQUEST, request("/validate"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
		ProblemDetail body = (ProblemDetail) response.getBody();
		assertThat(body.getType().toString()).isEqualTo("https://salob.local/problems/validation");
		List<?> errors = (List<?>) body.getProperties().get("errors");
		assertThat(errors).hasSize(1);
	}

	@Test
	void unexpectedError_doesNotLeakMessage() {
		ResponseEntity<Object> response = handler.handleAll(new IllegalStateException("secret database password"), null,
				request("/boom"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
		ProblemDetail body = (ProblemDetail) response.getBody();
		assertThat(body.getType().toString()).isEqualTo("https://salob.local/problems/internal-error");
		assertThat(body.getDetail()).isEqualTo("An unexpected error occurred");
		assertThat(body.getDetail()).doesNotContain("secret");
	}

	@Test
	void exceptionHandlerMappingIsUnambiguous() {
		assertThatCode(() -> new ExceptionHandlerMethodResolver(GlobalHttpExceptionHandler.class))
				.doesNotThrowAnyException();
	}

	@Test
	void traceIdIsAddedFromMdc() {
		MDC.put("traceId", "abc123");
		try {
			ResponseEntity<Object> response = handler.handleResponseStatus(
					new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found"), request("/not-found"));
			assertThat(((ProblemDetail) response.getBody()).getProperties()).containsEntry("traceId", "abc123");
		} finally {
			MDC.remove("traceId");
		}
	}

	private MethodArgumentNotValidException notValid() throws Exception {
		MethodParameter parameter = new MethodParameter(TestSubject.class.getDeclaredMethod("validate", Dto.class), 0);
		BeanPropertyBindingResult binding = new BeanPropertyBindingResult(new Dto(null), "dto");
		binding.addError(new FieldError("dto", "name", "must not be blank"));
		return new MethodArgumentNotValidException(parameter, binding);
	}

	static class TestSubject {
		@SuppressWarnings("unused")
		void validate(Dto dto) {
		}
	}

	record Dto(String name) {
	}
}
