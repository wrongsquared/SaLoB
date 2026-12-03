package com.salob.food_service.api.eatery.dto;

import com.salob.food_service.api.food_entry.dto.FoodEntryPreviewDTO;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.UUID;

public record EateryDetailedDTO(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID eateryId,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String address,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String typeLabel,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {
				"string", "null"}) String photoUrl,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<FoodEntryPreviewDTO> foodPreviews,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Boolean hasUserReported){
}
