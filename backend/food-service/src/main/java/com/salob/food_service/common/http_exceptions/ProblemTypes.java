package com.salob.food_service.common.http_exceptions;

import java.net.URI;
import org.springframework.http.HttpStatusCode;

/**
 * Stable RFC 9457 problem type URIs and titles. Clients (and tests) branch on
 * the {@code type} URI, never on {@code detail} text.
 */
public final class ProblemTypes {

	public static final String BASE = "https://salob.local/problems/";

	public static final URI VALIDATION = URI.create(BASE + "validation");
	public static final URI MISSING_HEADER = URI.create(BASE + "missing-header");
	public static final URI INTERNAL_ERROR = URI.create(BASE + "internal-error");

	public record Type(URI uri, String title) {
	}

	public static Type forStatus(HttpStatusCode status) {
		return switch (status.value()) {
			case 400 -> new Type(URI.create(BASE + "bad-request"), "Bad Request");
			case 401 -> new Type(URI.create(BASE + "unauthorized"), "Unauthorized");
			case 403 -> new Type(URI.create(BASE + "forbidden"), "Forbidden");
			case 404 -> new Type(URI.create(BASE + "not-found"), "Not Found");
			case 405 -> new Type(URI.create(BASE + "method-not-allowed"), "Method Not Allowed");
			case 406 -> new Type(URI.create(BASE + "not-acceptable"), "Not Acceptable");
			case 409 -> new Type(URI.create(BASE + "conflict"), "Conflict");
			case 415 -> new Type(URI.create(BASE + "unsupported-media-type"), "Unsupported Media Type");
			case 422 -> new Type(URI.create(BASE + "unprocessable-entity"), "Unprocessable Entity");
			case 429 -> new Type(URI.create(BASE + "too-many-requests"), "Too Many Requests");
			case 500 -> new Type(INTERNAL_ERROR, "Internal Server Error");
			case 503 -> new Type(URI.create(BASE + "service-unavailable"), "Service Unavailable");
			case 504 -> new Type(URI.create(BASE + "gateway-timeout"), "Gateway Timeout");
			default -> new Type(URI.create(BASE + "error"), "Error");
		};
	}

	private ProblemTypes() {
	}
}
