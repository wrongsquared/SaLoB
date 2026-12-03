package com.salob.user_service.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.ArraySchema;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import java.util.Objects;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

	private static final String BEARER = "bearerAuth";
	private static final String PROBLEM_JSON = "application/problem+json";
	private static final String PROBLEM_REF = "#/components/schemas/ProblemDetail";

	@Bean
	public OpenAPI salobOpenApi() {
		return new OpenAPI().info(new Info().title("SaLoB user-service API").version("v1"))
				.addSecurityItem(new SecurityRequirement().addList(BEARER))
				.components(new Components().addSecuritySchemes(BEARER,
						new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")));
	}

	@Bean
	public OpenApiCustomizer problemDetailCustomizer() {
		return openApi -> {
			if (openApi.getComponents() == null) {
				openApi.setComponents(new Components());
			}
			openApi.getComponents().addSchemas("ProblemDetail", problemDetailSchema());
			if (openApi.getPaths() == null) {
				return;
			}
			openApi.getPaths().values().stream().filter(Objects::nonNull)
					.flatMap(pathItem -> pathItem.readOperations().stream()).forEach(operation -> {
						ApiResponses responses = operation.getResponses();
						if (responses == null) {
							responses = new ApiResponses();
							operation.setResponses(responses);
						}
						responses.putIfAbsent("400", problemResponse("Bad Request"));
						responses.putIfAbsent("405", problemResponse("Method Not Allowed"));
						responses.putIfAbsent("406", problemResponse("Not Acceptable"));
						responses.putIfAbsent("415", problemResponse("Unsupported Media Type"));
						responses.putIfAbsent("500", problemResponse("Internal Server Error"));
						responses.forEach((status, response) -> {
							if ("204".equals(status)) {
								response.setContent(null);
								return;
							}
							if (response.getContent() != null && response.getContent().containsKey("*/*")) {
								var media = response.getContent().remove("*/*");
								response.getContent().put("application/json", media);
							}
						});
					});
		};
	}

	private ApiResponse problemResponse(String description) {
		return new ApiResponse().description(description)
				.content(new io.swagger.v3.oas.models.media.Content().addMediaType(PROBLEM_JSON,
						new io.swagger.v3.oas.models.media.MediaType().schema(new Schema<>().$ref(PROBLEM_REF))));
	}

	private Schema<?> problemDetailSchema() {
		ObjectSchema schema = new ObjectSchema();
		schema.addProperty("type", new StringSchema().format("uri").description("Stable problem type URI"));
		schema.addProperty("title", new StringSchema().description("Stable human-readable summary"));
		schema.addProperty("status", new IntegerSchema().format("int32").description("HTTP status code"));
		schema.addProperty("detail", new StringSchema().description("Specific, safe message"));
		schema.addProperty("instance", new StringSchema().description("Request path"));
		schema.addProperty("traceId", new StringSchema().description("Trace ID, when tracing is active"));
		ObjectSchema fieldError = new ObjectSchema();
		fieldError.addProperty("field", new StringSchema().description("Field or parameter path"));
		fieldError.addProperty("message", new StringSchema().description("Human-readable message"));
		fieldError.required(List.of("field", "message"));
		schema.addProperty("errors", new ArraySchema().items(fieldError));
		schema.required(List.of("type", "title", "status"));
		return schema;
	}
}
