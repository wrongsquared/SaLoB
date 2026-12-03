package com.salob.food_service.api.food_entry.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;
import lombok.Builder;

/**
 * Historical pricing data for a food entry.
 *
 * @param foodName
 *            - The name of the food item
 * @param sgCentsConsensusPrice
 *            - Using our 'Confidence' algorithm, the price most likely to be
 *            correct.
 * @param eateryId
 *            - The eatery UUID for this food entry
 * @param eateryAddress
 *            - The address of the eatery for this food entry
 * @param submitterUsername
 *            - Username of the submitter of the consensus entry
 * @param datePrices
 *            - Bucketed historical price points for the chart
 * @param communityEntries
 *            - Entries submitted on the consensus entry's date
 * @param consensusEntry
 *            - Full details of the consensus (best-confidence) entry
 */
@Builder
public record FoodEntryHistoricalDTO(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String foodName,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) int sgCentsConsensusPrice,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID eateryId,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String eateryAddress,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String submitterUsername,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<DatePrice> datePrices,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<FoodEntryPreviewDTO> communityEntries,
		@Schema(requiredMode = Schema.RequiredMode.REQUIRED) FoodEntryDetailedDTO consensusEntry) {
}
