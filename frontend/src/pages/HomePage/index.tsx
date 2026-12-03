import MapSection from './MapSection';
import ModeToggle from './ModeToggle';
import SearchBar from './SearchBar/SearchBar';
import FoodTagPicker from './FoodTagPicker';
import EateryPanel from './EateryPanel';
import SubmissionWizard from './SubmissionWizard/index';
import { useHomeState } from './useHomeState';

export default function HomePage() {
  const home = useHomeState();

  return (
    <div className="relative h-[calc(100vh-57px)] w-full overflow-hidden">
      <MapSection
        mode={home.mode}
        bounds={home.bounds}
        selectedFoods={home.selectedFoods}
        onBoundsChange={home.setBounds}
        onSelectEatery={home.selectEatery}
      />

      <div className="pointer-events-none absolute inset-x-0 top-0 z-10 flex flex-col items-center gap-3 px-4 pt-4">
        <div className="pointer-events-auto">
          <ModeToggle mode={home.mode} onChange={home.setMode} />
        </div>
        <div className="pointer-events-auto w-full max-w-md">
          {home.mode === 'eatery' ? (
            <SearchBar onSelect={home.selectEatery} />
          ) : (
            <FoodTagPicker selectedFoods={home.selectedFoods} onAdd={home.addFood} onRemove={home.removeFood} />
          )}
        </div>
      </div>

      <EateryPanel
        selectedEateryId={home.selectedEateryId}
        onClose={home.closeSidebar}
        onSubmitPrice={home.openWizard}
      />
      <SubmissionWizard
        open={home.wizard.open}
        preselectedEateryId={home.wizard.preselectedEateryId}
        onOpenChange={home.handleWizardOpenChange}
      />
    </div>
  );
}
