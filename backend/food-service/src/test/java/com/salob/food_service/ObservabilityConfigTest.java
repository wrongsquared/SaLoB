package com.salob.food_service;

import org.junit.jupiter.api.Test;

class ObservabilityConfigTest {

	@Test
	void tracingAutoConfigurationIsOnTheClasspath() throws ClassNotFoundException {
		// Boot 4 ships tracing auto-configuration in
		// spring-boot-micrometer-tracing-opentelemetry.
		Class.forName("org.springframework.boot.micrometer.tracing.opentelemetry.autoconfigure"
				+ ".OpenTelemetryTracingAutoConfiguration");
	}

	@Test
	void otlpHttpExporterIsOnTheClasspath() throws ClassNotFoundException {
		Class.forName("io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter");
	}
}
