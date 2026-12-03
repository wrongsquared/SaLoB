import { useCallback, useState } from 'react';
import type { Bounds } from '@/shared/api/types';

export type MapMode = 'eatery' | 'food';

interface WizardState {
  open: boolean;
  preselectedEateryId: string | null;
}

const CLOSED_WIZARD: WizardState = { open: false, preselectedEateryId: null };

export function useHomeState() {
  const [mode, setModeState] = useState<MapMode>('eatery');
  const [selectedEateryId, setSelectedEateryId] = useState<string | null>(null);
  const [selectedFoods, setSelectedFoods] = useState<string[]>([]);
  const [bounds, setBounds] = useState<Bounds | null>(null);
  const [wizard, setWizard] = useState<WizardState>(CLOSED_WIZARD);

  const setMode = useCallback((next: MapMode) => {
    setModeState(next);
    setSelectedEateryId(null);
  }, []);

  const selectEatery = useCallback((eateryId: string) => {
    setSelectedEateryId(eateryId);
  }, []);

  const closeSidebar = useCallback(() => {
    setSelectedEateryId(null);
  }, []);

  const addFood = useCallback((foodName: string) => {
    setSelectedFoods((current) =>
      current.length < 5 && !current.includes(foodName) ? [...current, foodName] : current,
    );
  }, []);

  const removeFood = useCallback((foodName: string) => {
    setSelectedFoods((current) => current.filter((food) => food !== foodName));
  }, []);

  const openWizard = useCallback((eateryId?: string | null) => {
    setWizard({ open: true, preselectedEateryId: eateryId ?? null });
  }, []);

  const closeWizard = useCallback(() => {
    setWizard(CLOSED_WIZARD);
  }, []);

  const handleWizardOpenChange = useCallback(
    (open: boolean) => {
      if (open) {
        setWizard((current) => ({ ...current, open: true }));
      } else {
        closeWizard();
      }
    },
    [closeWizard],
  );

  return {
    mode,
    setMode,
    selectedEateryId,
    selectEatery,
    closeSidebar,
    selectedFoods,
    addFood,
    removeFood,
    bounds,
    setBounds,
    wizard,
    openWizard,
    closeWizard,
    handleWizardOpenChange,
  };
}
