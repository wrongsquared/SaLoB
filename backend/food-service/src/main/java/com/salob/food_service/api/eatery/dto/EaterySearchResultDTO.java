package com.salob.food_service.api.eatery.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

public record EaterySearchResultDTO(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<EateryPreviewDTO> local,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<OneMapEateryDTO> onemap) {
}
