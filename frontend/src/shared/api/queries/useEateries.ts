import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, type CreateEateryInput } from '../endpoints';
import { ApiError } from '../http';
import { QK, qk } from '../keys';
import type { Bounds, EateryDetail } from '../types';

export function useEateriesWithinBounds(bounds: Bounds | null) {
  return useQuery({
    queryKey: qk.eateryWithinBounds(bounds),
    queryFn: async () => {
      if (!bounds) return [];
      return api.eateries.withinBounds(bounds);
    },
    enabled: !!bounds,
    staleTime: 30_000,
    placeholderData: keepPreviousData,
  });
}

export function useEateryDetail(eateryId: string | null) {
  return useQuery({
    queryKey: qk.eateryDetail(eateryId),
    queryFn: () => api.eateries.detail(eateryId!),
    enabled: !!eateryId,
    staleTime: 60_000,
  });
}

export function useEaterySearch(searchQuery: string) {
  return useQuery({
    queryKey: qk.eaterySearch(searchQuery),
    queryFn: async () => {
      if (!searchQuery.trim()) return [];
      return api.eateries.search(searchQuery);
    },
    enabled: searchQuery.trim().length > 0,
    staleTime: 30_000,
  });
}

export function useEaterySearchCombined(searchQuery: string) {
  return useQuery({
    queryKey: qk.eaterySearchCombined(searchQuery),
    queryFn: () => api.eateries.searchCombined(searchQuery),
    enabled: searchQuery.trim().length > 0,
    staleTime: 30_000,
  });
}

export function useEateryTypes() {
  return useQuery({
    queryKey: ['eatery-types'],
    queryFn: () => api.eateries.types(),
    staleTime: 300_000,
  });
}

export function useDefaultEateryTypeId() {
  const { data: eateryTypes } = useEateryTypes();
  return eateryTypes?.[0]?.id ?? null;
}

export function useCreateEatery() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (body: CreateEateryInput) => api.eateries.create(body),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: QK.EATERIES_SEARCH });
      queryClient.invalidateQueries({ queryKey: QK.EATERIES_SEARCH_COMBINED });
    },
  });
}

export function useReportEateryClosed() {
  const queryClient = useQueryClient();

  const markReported = (eateryId: string) => {
    queryClient.setQueryData(qk.eateryDetail(eateryId), (old: EateryDetail | undefined) =>
      old ? { ...old, hasUserReported: true } : old,
    );
  };

  return useMutation({
    mutationFn: (eateryId: string) => api.eateries.reportClosed(eateryId),
    onSuccess: (_data, eateryId) => {
      markReported(eateryId);
      queryClient.invalidateQueries({ queryKey: QK.EATERIES_DETAIL });
    },
    onError: (error, eateryId) => {
      // 409 means this user already reported the eatery.
      if (error instanceof ApiError && error.status === 409) {
        markReported(eateryId);
      }
    },
  });
}
