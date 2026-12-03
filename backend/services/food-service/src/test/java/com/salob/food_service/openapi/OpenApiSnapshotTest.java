package com.salob.food_service.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.salob.food_service.api.eatery.EateryController;
import com.salob.food_service.api.eatery.EateryService;
import com.salob.food_service.api.eatery_type.EateryTypeController;
import com.salob.food_service.api.eatery_type.EateryTypeRepository;
import com.salob.food_service.api.food.FoodController;
import com.salob.food_service.api.food.FoodService;
import com.salob.food_service.api.food_entry.FoodEntryController;
import com.salob.food_service.api.food_entry.FoodEntryService;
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
 * contracts/food-service-openapi.json.
 *
 * <p>
 * Web-slice only: no PostGIS, Redis, Kafka broker or gRPC required.
 */
@WebMvcTest(controllers = {EateryController.class, EateryTypeController.class, FoodController.class,
		FoodEntryController.class}, properties = "springdoc.querydsl.enabled=false")
@AutoConfigureMockMvc(addFilters = false)
@EnableConfigurationProperties(SpringDocConfigProperties.class)
@Import({SpringDocConfiguration.class, SpringDocWebMvcConfiguration.class,
		com.salob.food_service.config.OpenApiConfig.class})
class OpenApiSnapshotTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private EateryService eateryService;

	@MockitoBean
	private EateryTypeRepository eateryTypeRepo;

	@MockitoBean
	private FoodService foodService;

	@MockitoBean
	private FoodEntryService foodEntryService;

	@Test
	void writesOpenApiSnapshot() throws Exception {
		String json = mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn().getResponse()
				.getContentAsString();

		String outDir = System.getenv("OPENAPI_OUT_DIR");
		Path out = outDir != null && !outDir.isBlank()
				? Path.of(outDir, "food-service-openapi.json")
				: Path.of("..", "..", "..", "contracts", "food-service-openapi.json").normalize();
		assertThat(json).contains("\"ProblemDetail\"");
		assertThat(json).contains("application/problem+json");

		JsonNode root = new ObjectMapper().readTree(json);
		assertSuccessRef(root, "/api/food-entries/historical-data/{foodEntryId}", "get", "FoodEntryHistoricalDTO");
		assertSuccessRef(root, "/api/food-entries/{foodEntryId}/details", "get", "FoodEntryDetailedDTO");
		assertSuccessRef(root, "/api/eateries/{eateryId}", "get", "EateryDetailedDTO");
		assertThat(root.path("paths").path("/api/food-entries/submit").path("post").path("responses").has("204"))
				.isTrue();
		assertThat(root.path("paths").path("/api/food-entries/{foodEntryId}/vote").path("post").path("responses")
				.has("204")).isTrue();
		assertThat(root.path("paths").path("/api/eateries/{eateryId}/report-closed").path("post").path("responses")
				.has("204")).isTrue();
		assertThat(root.path("paths").path("/api/eateries/search").path("get").path("responses").path("204")
				.has("content")).isFalse();

		JsonNode eateryMap = root.path("components").path("schemas").path("EateryMapDTO");
		assertThat(eateryMap.path("required").toString()).contains("\"eateryId\"", "\"name\"", "\"latitude\"",
				"\"longitude\"", "\"typeLabel\"");

		JsonNode eateryDetailed = root.path("components").path("schemas").path("EateryDetailedDTO");
		assertThat(eateryDetailed.path("properties").path("photoUrl").path("type").toString()).contains("\"null\"");

		JsonNode preview = root.path("components").path("schemas").path("FoodEntryPreviewDTO");
		assertThat(preview.path("properties").path("currentUserVote").path("type").toString()).contains("\"null\"");

		JsonNode submission = root.path("components").path("schemas").path("FoodEntrySubmissionRequest");
		assertThat(submission.path("required").toString()).contains("\"eateryId\"", "\"foodId\"", "\"priceSgCents\"");

		JsonNode vote = root.path("components").path("schemas").path("VoteRequest");
		assertThat(vote.path("required").toString()).contains("\"isUpvote\"");
		assertThat(vote.path("properties").path("isUpvote").path("type").toString()).contains("\"null\"");

		JsonNode foodCreation = root.path("components").path("schemas").path("FoodCreationRequest");
		assertThat(foodCreation.path("properties").path("foodName").path("minLength").asInt())
				.isGreaterThanOrEqualTo(1);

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
