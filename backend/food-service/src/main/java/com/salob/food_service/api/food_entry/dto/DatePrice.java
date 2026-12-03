package com.salob.food_service.api.food_entry.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

public record DatePrice(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant date,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Integer sgCents,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Double confidence,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Integer entryCount) {
}
