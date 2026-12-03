package com.salob.food_service.api.food_entry;

import com.salob.food_service.api.food_entry.dto.FoodEntryDetailedDTO;
import com.salob.food_service.api.food_entry.dto.FoodEntryHistoricalDTO;
import com.salob.food_service.api.food_entry.dto.FoodEntryMapDTO;
import com.salob.food_service.api.food_entry.dto.FoodEntrySubmissionRequest;
import com.salob.food_service.api.food_entry.dto.VoteRequest;
import jakarta.validation.Valid;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/food-entries")
public class FoodEntryController {

	private final FoodEntryService foodEntryService;

	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = FoodEntryHistoricalDTO.class))),
			@ApiResponse(responseCode = "404", description = "Not Found", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/ProblemDetail")))})
	@GetMapping("/historical-data/{foodEntryId}")
	public ResponseEntity<FoodEntryHistoricalDTO> getFoodEntryHistoricalData(@Valid @PathVariable UUID foodEntryId,
			@Valid @RequestParam Instant startDate, @RequestHeader(value = "X-User-Id", required = false) UUID userId) {
		// startDate cannot be in the future
		if (startDate.isAfter(Instant.now())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "startDate cannot be in the future");
		}

		// 1-year hard limit - clamp
		Instant oneYearAgo = Instant.now().minus(Duration.ofDays(365));
		Instant clampedStartDate = startDate.isBefore(oneYearAgo) ? oneYearAgo : startDate;

		FoodEntryHistoricalDTO foodEntryDetailed = foodEntryService.getFoodEntryHistoricalData(foodEntryId,
				clampedStartDate, userId);
		return ResponseEntity.ok(foodEntryDetailed);
	}

	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = FoodEntryDetailedDTO.class))),
			@ApiResponse(responseCode = "404", description = "Not Found", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/ProblemDetail")))})
	@GetMapping("/{foodEntryId}/details")
	public ResponseEntity<FoodEntryDetailedDTO> getFoodEntryDetails(@Valid @PathVariable UUID foodEntryId) {
		FoodEntryDetailedDTO details = foodEntryService.getFoodEntryDetailed(foodEntryId);
		return ResponseEntity.ok(details);
	}

	@ApiResponses({@ApiResponse(responseCode = "204", description = "No Content"),
			@ApiResponse(responseCode = "404", description = "Not Found", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/ProblemDetail"))),
			@ApiResponse(responseCode = "409", description = "Conflict", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/ProblemDetail")))})
	@PostMapping("/submit")
	public ResponseEntity<Void> submitFoodEntry(@Valid @RequestHeader("X-User-Id") UUID id,
			@RequestHeader(value = "Idempotency-Key", required = false) UUID idempotencyKey,
			@Valid @RequestBody FoodEntrySubmissionRequest req) {
		foodEntryService.submitFoodEntry(id, req, idempotencyKey);
		return ResponseEntity.noContent().build();
	}

	@ApiResponses({@ApiResponse(responseCode = "204", description = "No Content"),
			@ApiResponse(responseCode = "404", description = "Not Found", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/ProblemDetail")))})
	@PostMapping("/{foodEntryId}/vote")
	public ResponseEntity<Void> castVote(@Valid @PathVariable UUID foodEntryId,
			@Valid @RequestHeader("X-User-Id") UUID voterId, @Valid @RequestBody VoteRequest req) {
		foodEntryService.castVote(voterId, foodEntryId, req.isUpvote());
		return ResponseEntity.noContent().build();
	}

	/**
	 * Fetch food entries within a bounding box (food mode map view). Results are
	 * deduplicated by (eatery, food), keeping highest confidence. Example:
	 * /api/food-entries/within-bounds?minLat=1.27&maxLat=1.32&minLon=103.80&maxLon=103.86
	 */
	@GetMapping("/within-bounds")
	public ResponseEntity<List<FoodEntryMapDTO>> getFoodEntriesWithinBounds(@Valid @RequestParam double minLat,
			@Valid @RequestParam double maxLat, @Valid @RequestParam double minLon,
			@Valid @RequestParam double maxLon) {
		if (minLat >= maxLat || minLon >= maxLon) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"minLat must be less than maxLat and minLon must be less than maxLon");
		}

		List<FoodEntryMapDTO> entries = foodEntryService.findFoodEntriesWithinBounds(minLat, maxLat, minLon, maxLon);
		return ResponseEntity.ok(entries);
	}
}
