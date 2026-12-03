package com.salob.food_service.api.eatery_type;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public interface EateryTypeProjection {
	@Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	UUID getId();

	@Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	String getLabel();
}
