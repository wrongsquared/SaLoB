import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useAuthStore } from '@/stores/authStore';
import { api } from '../endpoints';
import { QK } from '../keys';
import type { GoogleLoginRequest, LoginRequest, RegisterRequest } from '../types';

// Each mutation chains sequential API calls in mutationFn.
// The token is saved immediately so the subsequent /users/me call
// includes the Bearer header.
export function useLoginMutation() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (req: LoginRequest) => {
      const data = await api.auth.login(req);
      useAuthStore.getState().login(data.jwt);
      const user = await api.users.me();
      useAuthStore.getState().setUser(user);
      return user;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: QK.AUTH_ME });
    },
  });
}

export function useGoogleLoginMutation() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (idToken: string) => {
      const body: GoogleLoginRequest = { idToken };
      const data = await api.auth.google(body);
      useAuthStore.getState().login(data.jwt);
      const user = await api.users.me();
      useAuthStore.getState().setUser(user);
      return user;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: QK.AUTH_ME });
    },
  });
}

export function useRegisterMutation() {
  return useMutation({
    mutationFn: async (req: RegisterRequest) => {
      await api.auth.register(req);
      const data = await api.auth.login({
        usernameOrEmail: req.email,
        password: req.password,
      });
      useAuthStore.getState().login(data.jwt);
      const user = await api.users.me();
      useAuthStore.getState().setUser(user);
      return user;
    },
  });
}
