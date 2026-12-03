package com.salob.food_service.api.food_entry.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record VoteRequest(@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {
		"boolean", "null"}) Boolean isUpvote){
}
