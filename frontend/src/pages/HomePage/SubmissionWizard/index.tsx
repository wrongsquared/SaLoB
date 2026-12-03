import { useAuthGuard } from '@/shared/hooks/useAuthGuard';
import { Plus } from 'lucide-react';
import SubmissionWizardContent from './SubmissionWizardContent';
import { Dialog } from '@/components/ui/dialog';

interface SubmissionWizardProps {
  open: boolean;
  preselectedEateryId: string | null;
  onOpenChange: (open: boolean) => void;
}

export default function SubmissionWizard({ open, preselectedEateryId, onOpenChange }: SubmissionWizardProps) {
  const guard = useAuthGuard();

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      {!open && (
        <button
          type="button"
          onClick={() => guard(() => onOpenChange(true))}
          className="absolute bottom-6 right-6 z-20 flex h-14 w-14 items-center justify-center rounded-full bg-primary-700 text-white shadow-lg transition-transform hover:scale-105 hover:bg-primary-600"
          aria-label="Submit price"
        >
          <Plus size={24} />
        </button>
      )}
      {open && (
        <SubmissionWizardContent preselectedEateryId={preselectedEateryId} onClose={() => onOpenChange(false)} />
      )}
    </Dialog>
  );
}
