import { useAuthStore } from '@/stores/authStore';

export function useAuthGuard() {
  const isAuthenticated = useAuthStore((s) => !!s.token);
  const openPrompt = useAuthStore((s) => s.openPrompt);

  return (action: () => void) => {
    if (!isAuthenticated) {
      openPrompt();
      return;
    }
    action();
  };
}
