package com.salob.food_service.api.food_entry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.UUID;

public record FoodEntrySubmissionRequest(@NotNull(message = "Eatery ID is required") UUID eateryId,
		@NotNull(message = "Food ID is required") UUID foodId,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1") @Positive(message = "Price must be greater than zero") int priceSgCents) {
}
