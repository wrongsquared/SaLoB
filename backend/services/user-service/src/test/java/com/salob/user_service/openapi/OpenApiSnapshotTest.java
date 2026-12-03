package com.salob.user_service.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.salob.user_service.api.auth.AuthController;
import com.salob.user_service.api.auth.AuthService;
import com.salob.user_service.api.auth.GoogleAuthService;
import com.salob.user_service.api.auth.JwksController;
import com.salob.user_service.api.auth.JwtService;
import com.salob.user_service.api.users.UserController;
import com.salob.user_service.api.users.UserService;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Writes the springdoc-generated OpenAPI snapshot to
 * contracts/user-service-openapi.json.
 *
 * <p>
 * Web-slice only: no database, Redis, Kafka broker or gRPC required. Runs as
 * part of the normal test suite, so a controller change surfaces as a git diff.
 */
@WebMvcTest(controllers = {AuthController.class, JwksController.class,
		UserController.class}, properties = "springdoc.querydsl.enabled=false")
@AutoConfigureMockMvc(addFilters = false)
@EnableConfigurationProperties(SpringDocConfigProperties.class)
@Import({SpringDocConfiguration.class, SpringDocWebMvcConfiguration.class,
		com.salob.user_service.config.OpenApiConfig.class})
class OpenApiSnapshotTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private AuthService authService;

	@MockitoBean
	private GoogleAuthService googleAuthService;

	@MockitoBean
	private JwtService jwtService;

	@MockitoBean
	private UserService userService;

	@Test
	void writesOpenApiSnapshot() throws Exception {
		String json = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString();

		String outDir = System.getenv("OPENAPI_OUT_DIR");
		Path out = outDir != null && !outDir.isBlank()
				? Path.of(outDir, "user-service-openapi.json")
				: Path.of("..", "..", "..", "contracts", "user-service-openapi.json").normalize();
		assertThat(json).contains("\"ProblemDetail\"");
		assertThat(json).contains("application/problem+json");

		JsonNode root = new ObjectMapper().readTree(json);
		assertSuccessRef(root, "/api/auth/login", "post", "LoginResponse");
		assertSuccessRef(root, "/api/auth/google", "post", "LoginResponse");
		assertSuccessRef(root, "/api/users/me", "get", "MeResponse");
		assertThat(root.path("paths").path("/api/auth/register").path("post").path("responses").has("204")).isTrue();
		assertThat(root.path("paths").path("/api/auth/login").path("post").path("responses").path("200").path("content")
				.has("application/json")).isTrue();

		JsonNode me = root.path("components").path("schemas").path("MeResponse");
		assertThat(me.path("required").toString()).contains("\"id\"", "\"email\"", "\"username\"", "\"roles\"",
				"\"avatarUrl\"");
		assertThat(me.path("properties").path("avatarUrl").path("type").toString()).contains("\"null\"");

		Files.createDirectories(out.getParent());
		Files.writeString(out, json + "\n");
	}

	private static void assertSuccessRef(JsonNode root, String path, String method, String schema) {
		JsonNode response = root.path("paths").path(path).path(method).path("responses").path("200");
		assertThat(response.isMissingNode()).as("%s %s has no 200 response", method, path).isFalse();
		String ref = response.path("content").elements().next().path("schema").path("$ref").asText();
		assertThat(ref).endsWith("/" + schema);
	}
}
