import { request } from '../http';
import { zCreateFoodBody, zCreateFoodResponse, zSearchForFoodResponse } from '../generated/food-service/zod.gen';
import type { FoodCreationRequest, FoodSearchResult } from '../types';

export const foodsApi = {
  search: (search: string) =>
    request<FoodSearchResult[]>('/foods/search', {
      query: { search },
      schema: zSearchForFoodResponse,
    }),

  create: (body: FoodCreationRequest) =>
    request<FoodSearchResult>('/foods', {
      method: 'POST',
      body,
      bodySchema: zCreateFoodBody,
      schema: zCreateFoodResponse,
    }),
};
