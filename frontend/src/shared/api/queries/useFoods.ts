import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from '../endpoints';
import { QK, qk } from '../keys';
import type { FoodCreationRequest } from '../types';

export function useFoodSearch(searchQuery: string) {
  return useQuery({
    queryKey: qk.foodSearch(searchQuery),
    queryFn: async () => {
      if (!searchQuery.trim()) return [];
      return api.foods.search(searchQuery);
    },
    enabled: searchQuery.trim().length > 0,
    staleTime: 30_000,
  });
}

export function useCreateFood() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: (body: FoodCreationRequest) => api.foods.create(body),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: QK.FOODS_SEARCH });
    },
  });
}
