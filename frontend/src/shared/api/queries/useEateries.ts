import { useCallback, useState } from 'react';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useDebounce } from '@/shared/hooks/useDebounce';
import { api, type CreateEateryInput } from '../endpoints';
import { QK, qk } from '../keys';
import type { Bounds, EaterySearchCombinedResult } from '../types';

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

export type SearchFlattenedItem =
  | { kind: 'local'; eateryId: string; name: string; address: string }
  | { kind: 'onemap'; name: string; address: string | null };

export function flattenCombinedResults(results: EaterySearchCombinedResult | undefined): SearchFlattenedItem[] {
  if (!results) return [];
  return [
    ...results.local.map((r) => ({ kind: 'local' as const, ...r })),
    ...results.onemap.map((r) => ({ kind: 'onemap' as const, ...r })),
  ];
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

export function useEaterySelection() {
  const createEatery = useCreateEatery();
  const defaultTypeId = useDefaultEateryTypeId();
  const [creatingName, setCreatingName] = useState<string | null>(null);

  const selectItem = useCallback(
    async (item: SearchFlattenedItem, onSelected: (eateryId: string) => void) => {
      if (item.kind === 'local') {
        onSelected(item.eateryId);
        return true;
      }

      if (!defaultTypeId || !item.address) return false;
      setCreatingName(item.name);
      try {
        const eatery = await createEatery.mutateAsync({
          name: item.name,
          address: item.address,
          typeId: defaultTypeId,
        });
        onSelected(eatery.eateryId);
        return true;
      } catch {
        setCreatingName(null);
        return false;
      }
    },
    [createEatery, defaultTypeId],
  );

  return { creatingName, selectItem };
}

export function useEaterySearchInput() {
  const [input, setInput] = useState('');
  const debounced = useDebounce(input, 300);
  const { data: results, isLoading } = useEaterySearchCombined(debounced);
  const { creatingName, selectItem } = useEaterySelection();
  const items = flattenCombinedResults(results);
  return { input, setInput, items, isLoading, creatingName, selectItem };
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

  return useMutation({
    mutationFn: (eateryId: string) => api.eateries.reportClosed(eateryId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: QK.EATERIES_DETAIL });
    },
  });
}
