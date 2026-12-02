package com.salob.food_service.common.http_exceptions;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

class ProblemDetailErrorControllerTest {

	private final ProblemDetailErrorController controller = new ProblemDetailErrorController();

	@Test
	void errorDispatchIsProblemDetail() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, 404);
		request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, "/api/missing");

		ResponseEntity<ProblemDetail> response = controller.error(request);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
		assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
		assertThat(response.getBody().getType().toString()).isEqualTo("https://salob.local/problems/not-found");
		assertThat(response.getBody().getInstance().toString()).isEqualTo("/api/missing");
	}

	@Test
	void missingStatusFallsBackTo500() {
		ResponseEntity<ProblemDetail> response = controller.error(new MockHttpServletRequest());

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
		assertThat(response.getBody().getDetail()).isEqualTo("An unexpected error occurred");
	}
}
