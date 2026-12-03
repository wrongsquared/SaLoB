import { useAuthStore } from '@/stores/authStore';
import type { Bounds } from './types';

// Use `QK.*` (uppercase) for invalidation (prefix match).
// Use `qk.*` (lowercase) for query key construction (full key with params).

function roundBounds(b: Bounds | null): Bounds | null {
  if (!b) return null;
  return {
    minLat: Math.round(b.minLat * 100) / 100,
    maxLat: Math.round(b.maxLat * 100) / 100,
    minLon: Math.round(b.minLon * 100) / 100,
    maxLon: Math.round(b.maxLon * 100) / 100,
  };
}

function userSuffix(): string | null {
  return useAuthStore.getState().user?.id ?? null;
}

export const QK = {
  EATERIES_DETAIL: ['eateries', 'detail'],
  EATERIES_WITHIN_BOUNDS: ['eateries', 'within-bounds'],
  EATERIES_SEARCH: ['eateries', 'search'],
  EATERIES_SEARCH_COMBINED: ['eateries', 'search', 'combined'],
  FOODS_SEARCH: ['foods', 'search'],
  FOOD_ENTRIES_DETAIL: ['food-entries', 'detail'],
  FOOD_ENTRIES_WITHIN_BOUNDS: ['food-entries', 'within-bounds'],
  FOOD_ENTRIES_HISTORICAL: ['food-entries', 'historical'],
  AUTH_ME: ['auth', 'me'],
} as const;

export const qk = {
  eateryWithinBounds: (b: Bounds | null) => [...QK.EATERIES_WITHIN_BOUNDS, roundBounds(b)] as const,
  eateryDetail: (id: string | null) => [...QK.EATERIES_DETAIL, id, userSuffix()] as const,
  eaterySearch: (q: string) => [...QK.EATERIES_SEARCH, q] as const,
  eaterySearchCombined: (q: string) => [...QK.EATERIES_SEARCH_COMBINED, q] as const,
  eateryAllDetails: (b: Bounds | null) => ['eateries', 'all-details', roundBounds(b)] as const,
  foodSearch: (q: string) => [...QK.FOODS_SEARCH, q] as const,
  foodEntryWithinBounds: (b: Bounds | null) => [...QK.FOOD_ENTRIES_WITHIN_BOUNDS, roundBounds(b)] as const,
  foodEntryDetail: (id: string | null) => [...QK.FOOD_ENTRIES_DETAIL, id] as const,
  foodEntryHistorical: (id: string | null) => [...QK.FOOD_ENTRIES_HISTORICAL, id, userSuffix()] as const,
};
