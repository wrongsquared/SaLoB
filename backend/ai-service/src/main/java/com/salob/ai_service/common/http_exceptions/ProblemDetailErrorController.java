package com.salob.ai_service.common.http_exceptions;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.slf4j.MDC;
import org.springframework.boot.webmvc.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Covers container/filter-level errors that reach Boot's /error dispatch
 * instead of a controller, so they also use the RFC 9457 envelope.
 */
@Hidden
@Controller
@ResponseBody
public class ProblemDetailErrorController implements ErrorController {

	@RequestMapping("/error")
	public ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
		int code = statusCode(request);
		HttpStatus resolved = HttpStatus.resolve(code);
		HttpStatus status = resolved != null ? resolved : HttpStatus.INTERNAL_SERVER_ERROR;
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail(status));
		ProblemTypes.Type type = ProblemTypes.forStatus(status);
		problem.setType(type.uri());
		problem.setTitle(type.title());
		String original = (String) request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
		if (original != null) {
			try {
				problem.setInstance(URI.create(original));
			}
			catch (IllegalArgumentException ignored) {
				// leave instance unset when the original path is not a valid URI reference
			}
		}
		String traceId = MDC.get("traceId");
		if (traceId != null && !traceId.isBlank()) {
			problem.setProperty("traceId", traceId);
		}
		return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
	}

	private int statusCode(HttpServletRequest request) {
		Object value = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
		return value instanceof Integer code ? code : HttpStatus.INTERNAL_SERVER_ERROR.value();
	}

	private String detail(HttpStatus status) {
		return status.is5xxServerError() ? "An unexpected error occurred" : status.getReasonPhrase();
	}
}
