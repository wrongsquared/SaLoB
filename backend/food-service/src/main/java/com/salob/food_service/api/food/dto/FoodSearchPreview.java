package com.salob.food_service.api.food.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FoodSearchPreview {
	@Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	UUID foodId;
	@Schema(requiredMode = Schema.RequiredMode.REQUIRED)
	String foodName;
	@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"})
	String photoUrl;
}
