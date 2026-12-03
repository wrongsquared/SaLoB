package com.salob.food_service.api.food.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FoodCreationRequest(
		@NotBlank(message = "Food name is required") @Size(min = 1, max = 100, message = "Food name must be 1-100 characters") String foodName) {
}
