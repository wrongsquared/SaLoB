import { request } from '../http';
import {
  zCreateEateryBody,
  zCreateEateryResponse,
  zEateryPreviewDto,
  zGetAllEateryTypesResponse,
  zGetEateriesWithinBoundsResponse,
  zGetEateryDetailedResponse,
  zReportEateryClosedResponse,
  zSearchCombinedResponse,
} from '../generated/food-service/zod.gen';
import type {
  Bounds,
  EateryDetail,
  EateryMapItem,
  EaterySearchCombinedResult,
  EaterySearchResult,
  EateryTypeResponse,
} from '../types';

export interface CreateEateryInput {
  name: string;
  address: string;
  typeId: string;
}

// The endpoint returns 204 when there are no matches; the request layer
// short-circuits that case, so the 200 body schema is enough here.
const zEaterySearchResults = zEateryPreviewDto.array();

export const eateriesApi = {
  withinBounds: (bounds: Bounds) =>
    request<EateryMapItem[]>('/eateries/within-bounds', {
      query: bounds,
      schema: zGetEateriesWithinBoundsResponse,
    }),

  detail: (eateryId: string) =>
    request<EateryDetail>(`/eateries/${eateryId}`, {
      schema: zGetEateryDetailedResponse,
    }),

  search: async (search: string) => {
    const results = await request('/eateries/search', {
      query: { search },
      schema: zEaterySearchResults,
    });
    return results ?? [];
  },

  searchCombined: (search: string) =>
    request<EaterySearchCombinedResult>('/eateries/search/combined', {
      query: { search },
      schema: zSearchCombinedResponse,
    }),

  types: () =>
    request<EateryTypeResponse[]>('/eatery-types', {
      schema: zGetAllEateryTypesResponse,
    }),

  create: (body: CreateEateryInput) =>
    request<EaterySearchResult>('/eateries', {
      method: 'POST',
      body,
      bodySchema: zCreateEateryBody,
      schema: zCreateEateryResponse,
    }),

  reportClosed: (eateryId: string) =>
    request<void>(`/eateries/${eateryId}/report-closed`, {
      method: 'POST',
      schema: zReportEateryClosedResponse,
    }),
};
