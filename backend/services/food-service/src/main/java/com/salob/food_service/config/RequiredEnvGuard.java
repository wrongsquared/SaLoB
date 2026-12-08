package com.salob.food_service.config;

import java.util.List;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Fails startup with a readable checklist when required environment variables
 * are missing or blank.
 *
 * <p>
 * Keep {@link #REQUIRED} in sync with the {@code ${...}} placeholders in
 * {@code application*.yaml}; {@code RequiredEnvGuardTest} enforces this.
 */
@Configuration(proxyBeanMethods = false)
public class RequiredEnvGuard {

	static final List<String> REQUIRED = List.of("APP_PORT", "GOOGLE_PLACES_API_KEY", "GRPC_PORT",
			"KAFKA_BOOTSTRAP_SERVERS", "MINIO_ACCESS_KEY", "MINIO_BUCKET", "MINIO_ENDPOINT", "MINIO_SECRET_KEY",
			"ONEMAP_API_URL", "ONEMAP_EMAIL", "ONEMAP_PASSWORD", "POSTGRES_DB", "POSTGRES_HOST", "POSTGRES_PASSWORD",
			"POSTGRES_PORT", "POSTGRES_USER", "REDIS_HOST", "REDIS_PASSWORD", "REDIS_PORT", "SPRING_SECURITY_USER_NAME",
			"SPRING_SECURITY_USER_PASSWORD", "USER_SERVICE_GRPC_ADDRESS");

	@Bean
	static BeanFactoryPostProcessor validateRequiredEnvironment() {
		return beanFactory -> validate(beanFactory.getBean(Environment.class));
	}

	static void validate(Environment env) {
		if ("false".equalsIgnoreCase(env.getProperty("app.env-guard.enabled", "true"))) {
			return;
		}

		List<String> missing = REQUIRED.stream().filter(key -> env.getProperty(key) == null).toList();
		List<String> blank = REQUIRED.stream().filter(key -> isBlank(env, key)).toList();

		if (!missing.isEmpty() || !blank.isEmpty()) {
			throw new IllegalStateException(message(missing, blank));
		}
	}

	private static boolean isBlank(Environment env, String key) {
		String value = env.getProperty(key);
		return value != null && value.isBlank();
	}

	private static String message(List<String> missing, List<String> blank) {
		StringBuilder text = new StringBuilder();
		text.append("food-service cannot start: required environment variables are missing or blank.\n");
		if (!missing.isEmpty()) {
			text.append("\n  Missing lines:\n");
			missing.forEach(key -> text.append("    - ").append(key).append('\n'));
		}
		if (!blank.isEmpty()) {
			text.append("\n  Blank values (must be set):\n");
			blank.forEach(key -> text.append("    - ").append(key).append('\n'));
		}
		text.append("\nFix (from the repo root):\n");
		text.append("  cp backend/services/food-service/.env.example backend/services/food-service/.env\n");
		text.append("  then fill in the values above.\n");
		text.append("\nSee backend/services/food-service/README.md for what each value is used for.\n");
		return text.toString();
	}
}
