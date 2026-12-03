package com.salob.food_service.api.food_entry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;
import lombok.Builder;

@Builder
public record FoodEntryDetailedDTO(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID foodEntryId,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {
				"string", "null"}) String foodPhotoPresignedUrl,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant submittedAt,

		// Submitter Details (for display on the "historical data" graph page)
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID submitterId,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String submitterUsername,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED, types = {"string",
				"null"}) String submitterProfilePhotoPresignedUrl,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) Double submitterWtfScore,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long submitterTenureDays,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) long submitterEntriesSubmitted){
}
