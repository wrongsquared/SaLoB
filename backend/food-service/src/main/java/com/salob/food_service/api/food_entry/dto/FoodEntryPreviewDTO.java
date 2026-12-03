package com.salob.food_service.api.food_entry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record FoodEntryPreviewDTO(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID foodEntryId,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String name,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int sgCents,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int upvotes,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int downvotes,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {
				"string", "null"}) String photoPresignedUrl,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID submitterId,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string", "null"}) String submitterUsername,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"boolean", "null"}) Boolean currentUserVote){
}
