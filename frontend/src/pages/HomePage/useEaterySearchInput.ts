import { useCallback, useState } from 'react';
import { useCreateEatery, useDefaultEateryTypeId, useEaterySearchCombined } from '@/shared/api/queries';
import { useDebounce } from '@/shared/hooks/useDebounce';
import type { EaterySearchCombinedResult } from '@/shared/api/types';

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
        setCreatingName(null);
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
