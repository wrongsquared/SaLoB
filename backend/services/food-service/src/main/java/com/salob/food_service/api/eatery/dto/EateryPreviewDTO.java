package com.salob.food_service.api.eatery.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

public record EateryPreviewDTO(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID eateryId,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String address) {
}
