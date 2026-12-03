package com.salob.food_service.api.eatery.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record OneMapEateryDTO(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {
				"string", "null"}) String address){
}
