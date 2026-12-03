import { request } from '../http';
import { zSearchForFoodResponse } from '../generated/food-service/zod.gen';
import type { FoodSearchResult } from '../types';

export const foodsApi = {
  search: (search: string) =>
    request<FoodSearchResult[]>('/foods/search', {
      query: { search },
      schema: zSearchForFoodResponse,
    }),
};
