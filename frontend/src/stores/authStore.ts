import { create } from 'zustand';

interface AuthStore {
  token: string | null;
  promptOpen: boolean;
  login: (token: string) => void;
  logout: () => void;
  openPrompt: () => void;
  closePrompt: () => void;
}

export const useAuthStore = create<AuthStore>((set) => ({
  token: localStorage.getItem('auth_token'),
  promptOpen: false,
  login: (token) => {
    localStorage.setItem('auth_token', token);
    set({ token });
  },
  logout: () => {
    localStorage.removeItem('auth_token');
    set({ token: null });
  },
  openPrompt: () => set({ promptOpen: true }),
  closePrompt: () => set({ promptOpen: false }),
}));
