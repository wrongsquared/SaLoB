import { useQuery } from '@tanstack/react-query';
import { api } from '../endpoints';
import { qk } from '../keys';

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
