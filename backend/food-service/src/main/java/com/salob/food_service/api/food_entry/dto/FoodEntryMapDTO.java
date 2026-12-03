package com.salob.food_service.api.food_entry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * Lightweight DTO for food entries within a bounding box. Used by the map view
 * in food mode — one marker per unique food at each eatery.
 */
public record FoodEntryMapDTO(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID foodEntryId,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String foodName,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int sgCents,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID eateryId,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String eateryName,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) double latitude,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) double longitude) {
}
