package com.salob.food_service.api.food_entry.dto;

import jakarta.validation.constraints.NotNull;

public record VoteRequest(@NotNull(message = "Vote direction is required") Boolean isUpvote) {
}
