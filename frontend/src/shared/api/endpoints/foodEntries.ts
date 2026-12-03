import { request } from '../http';
import {
  zCastVoteBody,
  zGetFoodEntriesWithinBoundsResponse,
  zGetFoodEntryDetailsResponse,
  zGetFoodEntryHistoricalDataResponse,
  zSubmitFoodEntryBody,
} from '../generated/food-service/zod.gen';
import type {
  Bounds,
  FoodEntryDetail,
  FoodEntryMapItem,
  FoodEntrySubmissionRequest,
  FoodHistoricalData,
} from '../types';

export interface VoteInput {
  foodEntryId: string;
  isUpvote: boolean | null;
}

export const foodEntriesApi = {
  detail: (foodEntryId: string) =>
    request<FoodEntryDetail>(`/food-entries/${foodEntryId}/details`, {
      schema: zGetFoodEntryDetailsResponse,
    }),

  withinBounds: (bounds: Bounds) =>
    request<FoodEntryMapItem[]>('/food-entries/within-bounds', {
      query: bounds,
      schema: zGetFoodEntriesWithinBoundsResponse,
    }),

  historical: (foodEntryId: string, startDate: string) =>
    request<FoodHistoricalData>(`/food-entries/historical-data/${foodEntryId}`, {
      query: { startDate },
      schema: zGetFoodEntryHistoricalDataResponse,
    }),

  submit: (body: FoodEntrySubmissionRequest) =>
    request<void>('/food-entries/submit', {
      method: 'POST',
      body,
      bodySchema: zSubmitFoodEntryBody,
    }),

  vote: ({ foodEntryId, isUpvote }: VoteInput) =>
    request<void>(`/food-entries/${foodEntryId}/vote`, {
      method: 'POST',
      body: { isUpvote },
      bodySchema: zCastVoteBody,
    }),
};
