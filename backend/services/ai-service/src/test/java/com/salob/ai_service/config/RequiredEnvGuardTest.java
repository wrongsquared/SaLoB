package com.salob.ai_service.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

class RequiredEnvGuardTest {

	private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([A-Z][A-Z0-9_]*)(?::[^}]*)?}");

	@Test
	void requiredKeysMatchApplicationYaml() throws IOException {
		Set<String> fromYaml = new LinkedHashSet<>();
		for (String resource : new String[] { "application.yaml", "application-dev.yaml" }) {
			ClassPathResource file = new ClassPathResource(resource);
			if (!file.exists()) {
				continue;
			}
			String text = new String(file.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
			Matcher matcher = PLACEHOLDER.matcher(text);
			while (matcher.find()) {
				fromYaml.add(matcher.group(1));
			}
		}
		assertThat(RequiredEnvGuard.REQUIRED).containsExactlyInAnyOrderElementsOf(fromYaml);
	}

	@Test
	void failsWithAChecklistWhenAKeyIsMissing() {
		String victim = RequiredEnvGuard.REQUIRED.get(0);
		MockEnvironment env = new MockEnvironment();
		for (String key : RequiredEnvGuard.REQUIRED) {
			if (!key.equals(victim)) {
				env.setProperty(key, "set");
			}
		}

		assertThatThrownBy(() -> RequiredEnvGuard.validate(env)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("Missing lines")
			.hasMessageContaining(victim);
	}

	@Test
	void failsWhenAValueIsBlank() {
		MockEnvironment env = new MockEnvironment();
		RequiredEnvGuard.REQUIRED.forEach(key -> env.setProperty(key, "set"));
		String victim = RequiredEnvGuard.REQUIRED.get(0);
		env.setProperty(victim, "  ");

		assertThatThrownBy(() -> RequiredEnvGuard.validate(env)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("Blank values")
			.hasMessageContaining(victim);
	}
}
