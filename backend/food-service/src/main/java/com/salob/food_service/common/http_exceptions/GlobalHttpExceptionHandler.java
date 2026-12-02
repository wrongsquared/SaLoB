package com.salob.food_service.common.http_exceptions;

import com.salob.food_service.api._exceptions.EateryNotFoundException;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Returns every error as an RFC 9457 {@link ProblemDetail} with
 * {@code Content-Type: application/problem+json}.
 */
@Slf4j
@RestControllerAdvice
public class GlobalHttpExceptionHandler extends ResponseEntityExceptionHandler {

	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<Object> handleResponseStatus(ResponseStatusException ex, WebRequest request) {
		HttpStatusCode status = ex.getStatusCode();
		String detail = status.is5xxServerError() ? "An unexpected error occurred" : safeDetail(ex.getReason(), status);
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
		applyType(problem, status);
		return respond(status, problem, request);
	}

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problem = validationProblem();
		problem.setProperty("errors", fieldErrors(ex));
		return respond(status, problem, request);
	}

	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		ProblemDetail problem = validationProblem();
		problem.setProperty("errors", methodValidationErrors(ex));
		return respond(status, problem, request);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
		ProblemDetail problem = validationProblem();
		problem.setProperty("errors", ex.getConstraintViolations().stream().map(v -> Map.<String, String>of("field",
				String.valueOf(v.getPropertyPath()), "message", messageOf(v.getMessage()))).toList());
		return respond(HttpStatus.BAD_REQUEST, problem, request);
	}

	@ExceptionHandler(EateryNotFoundException.class)
	public ResponseEntity<Object> handleEateryNotFound(EateryNotFoundException ex, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
		problem.setType(ProblemTypes.forStatus(HttpStatus.NOT_FOUND).uri());
		problem.setTitle("Not Found");
		return respond(HttpStatus.NOT_FOUND, problem, request);
	}

	@ExceptionHandler(MissingRequestHeaderException.class)
	public ResponseEntity<Object> handleMissingHeader(MissingRequestHeaderException ex, WebRequest request) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
				"Missing required header: " + ex.getHeaderName());
		problem.setType(ProblemTypes.MISSING_HEADER);
		problem.setTitle("Missing required header");
		return respond(HttpStatus.BAD_REQUEST, problem, request);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<Object> handleAll(Exception ex, HandlerMethod handler, WebRequest request) {
		if (handler != null) {
			log.error("{}#{} — unexpected error", handler.getBeanType().getSimpleName(), handler.getMethod().getName(),
					ex);
		} else {
			log.error("Unexpected error", ex);
		}
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,
				"An unexpected error occurred");
		problem.setType(ProblemTypes.INTERNAL_ERROR);
		problem.setTitle("Internal Server Error");
		return respond(HttpStatus.INTERNAL_SERVER_ERROR, problem, request);
	}

	// --- inherited tail (TypeMismatch, NoResourceFound, 405/415, ...) ---------

	@Override
	protected ProblemDetail createProblemDetail(Exception ex, HttpStatusCode status, String defaultDetail,
			String detailMessageCode, Object[] detailMessageArguments, WebRequest request) {
		ProblemDetail problem = super.createProblemDetail(ex, status, defaultDetail, detailMessageCode,
				detailMessageArguments, request);
		applyType(problem, status);
		return problem;
	}

	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		ProblemDetail problem;
		if (body instanceof ProblemDetail existing) {
			problem = existing;
		} else if (ex instanceof ErrorResponse errorResponse) {
			problem = errorResponse.updateAndGetBody(getMessageSource(), LocaleContextHolder.getLocale());
		} else {
			problem = createProblemDetail(ex, statusCode, "An unexpected error occurred", null, null, request);
		}
		applyType(problem, statusCode);
		enrich(problem, request);
		headers.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
		return super.handleExceptionInternal(ex, problem, headers, statusCode, request);
	}

	private ProblemDetail validationProblem() {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Request validation failed");
		problem.setType(ProblemTypes.VALIDATION);
		problem.setTitle("Request validation failed");
		return problem;
	}

	private ResponseEntity<Object> respond(HttpStatusCode status, ProblemDetail problem, WebRequest request) {
		enrich(problem, request);
		HttpHeaders headers = new HttpHeaders();
		headers.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
		return new ResponseEntity<>(problem, headers, status);
	}

	private void applyType(ProblemDetail problem, HttpStatusCode status) {
		ProblemTypes.Type type = ProblemTypes.forStatus(status);
		problem.setType(type.uri());
		problem.setTitle(type.title());
	}

	private void enrich(ProblemDetail problem, WebRequest request) {
		if (request instanceof ServletWebRequest servletRequest) {
			try {
				problem.setInstance(URI.create(servletRequest.getRequest().getRequestURI()));
			} catch (IllegalArgumentException ignored) {
				// leave instance unset when the request path is not a valid URI reference
			}
		}
		String traceId = MDC.get("traceId");
		if (traceId != null && !traceId.isBlank()) {
			problem.setProperty("traceId", traceId);
		}
	}

	private List<Map<String, String>> fieldErrors(MethodArgumentNotValidException ex) {
		List<Map<String, String>> errors = new ArrayList<>();
		for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
			errors.add(Map.of("field", fieldError.getField(), "message", messageOf(fieldError.getDefaultMessage())));
		}
		return errors;
	}

	private List<Map<String, String>> methodValidationErrors(HandlerMethodValidationException ex) {
		List<Map<String, String>> errors = new ArrayList<>();
		for (ParameterValidationResult result : ex.getParameterValidationResults()) {
			String field = result.getMethodParameter().getParameterName();
			if (field == null) {
				field = "param" + result.getMethodParameter().getParameterIndex();
			}
			for (var resolvable : result.getResolvableErrors()) {
				errors.add(Map.of("field", field, "message", messageOf(resolvable.getDefaultMessage())));
			}
		}
		return errors;
	}

	private String safeDetail(String reason, HttpStatusCode status) {
		if (reason != null && !reason.isBlank()) {
			return reason;
		}
		HttpStatus resolved = HttpStatus.resolve(status.value());
		return resolved != null ? resolved.getReasonPhrase() : "Error";
	}

	private String messageOf(String defaultMessage) {
		return defaultMessage == null ? "Invalid value" : defaultMessage;
	}
}
