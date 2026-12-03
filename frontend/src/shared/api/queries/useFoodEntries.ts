import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, type VoteInput } from '../endpoints';
import { QK, qk } from '../keys';
import type { Bounds, FoodEntrySubmissionRequest } from '../types';

export function useFoodEntryDetail(foodEntryId: string | null) {
  return useQuery({
    queryKey: qk.foodEntryDetail(foodEntryId),
    queryFn: () => api.foodEntries.detail(foodEntryId!),
    enabled: !!foodEntryId,
    staleTime: 60_000,
  });
}

export function useFoodEntriesWithinBounds(bounds: Bounds | null) {
  return useQuery({
    queryKey: qk.foodEntryWithinBounds(bounds),
    queryFn: async () => {
      if (!bounds) return [];
      return api.foodEntries.withinBounds(bounds);
    },
    enabled: !!bounds,
    staleTime: 30_000,
    placeholderData: keepPreviousData,
  });
}

export function useFoodHistoricalData(foodEntryId: string | null) {
  return useQuery({
    queryKey: qk.foodEntryHistorical(foodEntryId),
    queryFn: () => {
      const startDate = new Date(Date.now() - 90 * 24 * 60 * 60 * 1000).toISOString();
      return api.foodEntries.historical(foodEntryId!, startDate);
    },
    enabled: !!foodEntryId,
    staleTime: 120_000,
  });
}

export function useSubmitFoodEntry() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (body: FoodEntrySubmissionRequest) => api.foodEntries.submit(body),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: QK.EATERIES_DETAIL });
      queryClient.invalidateQueries({ queryKey: QK.EATERIES_WITHIN_BOUNDS });
      queryClient.invalidateQueries({ queryKey: QK.FOOD_ENTRIES_ALL });
    },
  });
}

export function useVote() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (input: VoteInput) => api.foodEntries.vote(input),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: QK.EATERIES_DETAIL });
      queryClient.invalidateQueries({ queryKey: QK.FOOD_ENTRIES_HISTORICAL });
    },
  });
}
