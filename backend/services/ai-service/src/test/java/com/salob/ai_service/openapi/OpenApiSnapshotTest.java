package com.salob.ai_service.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.salob.ai_service.api.chat.ChatController;
import com.salob.ai_service.api.chat.ChatService;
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
 * Writes the springdoc-generated OpenAPI snapshot to contracts/ai-service-openapi.json.
 *
 * <p>
 * Web-slice only: no LLM, gRPC or database required.
 */
@WebMvcTest(controllers = ChatController.class, properties = "springdoc.querydsl.enabled=false")
@AutoConfigureMockMvc(addFilters = false)
@EnableConfigurationProperties(SpringDocConfigProperties.class)
@Import({SpringDocConfiguration.class, SpringDocWebMvcConfiguration.class,
		com.salob.ai_service.config.OpenApiConfig.class})
class OpenApiSnapshotTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ChatService chatService;

	@Test
	void writesOpenApiSnapshot() throws Exception {
		String json = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString();

		String outDir = System.getenv("OPENAPI_OUT_DIR");
		Path out = outDir != null && !outDir.isBlank()
				? Path.of(outDir, "ai-service-openapi.json")
				: Path.of("..", "..", "..", "contracts", "ai-service-openapi.json").normalize();

		assertThat(json).contains("\"ProblemDetail\"");
		assertThat(json).contains("application/problem+json");

		JsonNode root = new ObjectMapper().readTree(json);
		JsonNode chatMessage = root.path("components").path("schemas").path("ChatMessageDto");
		assertThat(chatMessage.path("properties").path("content").path("minLength").asInt()).isGreaterThanOrEqualTo(1);
		JsonNode chatRequest = root.path("components").path("schemas").path("ChatStreamRequest");
		assertThat(chatRequest.path("properties").path("message").path("minLength").asInt()).isGreaterThanOrEqualTo(1);

		Files.createDirectories(out.getParent());
		Files.writeString(out, json + "\n");
	}
}
