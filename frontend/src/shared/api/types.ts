import type { z } from 'zod';
import type {
  zCreateEateryRequest,
  zDatePrice,
  zEateryDetailedDto,
  zEateryMapDto,
  zEateryPreviewDto,
  zEaterySearchResultDto,
  zEateryTypeProjection,
  zFoodCreationRequest,
  zFoodEntryDetailedDto,
  zFoodEntryHistoricalDto,
  zFoodEntryMapDto,
  zFoodEntryPreviewDto,
  zFoodEntrySubmissionRequest,
  zFoodSearchPreview,
  zGetEateriesWithinBoundsQuery,
  zOneMapEateryDto,
} from './generated/food-service/zod.gen';
import type {
  zGoogleLoginRequest,
  zLoginRequest,
  zLoginResponse,
  zMeResponse,
  zProblemDetail,
  zRegisterRequest,
} from './generated/user-service/zod.gen';

// Food-service payloads
export type EateryMapItem = z.infer<typeof zEateryMapDto>;
export type FoodEntryMapItem = z.infer<typeof zFoodEntryMapDto>;
export type FoodPreview = z.infer<typeof zFoodEntryPreviewDto>;
export type EateryDetail = z.infer<typeof zEateryDetailedDto>;
export type EaterySearchResult = z.infer<typeof zEateryPreviewDto>;
export type FoodSearchResult = z.infer<typeof zFoodSearchPreview>;
export type FoodEntryDetail = z.infer<typeof zFoodEntryDetailedDto>;
export type DatePrice = z.infer<typeof zDatePrice>;
export type FoodHistoricalData = z.infer<typeof zFoodEntryHistoricalDto>;
export type FoodCreationRequest = z.infer<typeof zFoodCreationRequest>;
export type CreateEateryRequest = z.infer<typeof zCreateEateryRequest>;
export type FoodEntrySubmissionRequest = z.infer<typeof zFoodEntrySubmissionRequest>;
export type EaterySearchCombinedResult = z.infer<typeof zEaterySearchResultDto>;
export type OneMapEateryItem = z.infer<typeof zOneMapEateryDto>;
export type EateryTypeResponse = z.infer<typeof zEateryTypeProjection>;
export type Bounds = z.infer<typeof zGetEateriesWithinBoundsQuery>;

// User-service payloads
export type User = z.infer<typeof zMeResponse>;
export type LoginRequest = z.infer<typeof zLoginRequest>;
export type LoginResponse = z.infer<typeof zLoginResponse>;
export type RegisterRequest = z.infer<typeof zRegisterRequest>;
export type GoogleLoginRequest = z.infer<typeof zGoogleLoginRequest>;

// RFC 9457 error envelope
export type ProblemDetail = z.infer<typeof zProblemDetail>;
