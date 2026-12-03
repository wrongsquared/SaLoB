import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useAuthStore } from '@/stores/authStore';
import { api } from '../endpoints';
import { QK } from '../keys';
import type { GoogleLoginRequest, LoginRequest, RegisterRequest } from '../types';

export function useCurrentUser() {
  const token = useAuthStore((s) => s.token);

  return useQuery({
    queryKey: QK.AUTH_ME,
    queryFn: () => api.users.me(),
    enabled: !!token,
    retry: false,
    staleTime: Infinity,
  });
}

export function useLogout() {
  const queryClient = useQueryClient();

  return () => {
    useAuthStore.getState().logout();
    queryClient.removeQueries();
  };
}

// Each mutation chains sequential API calls in mutationFn.
// The token is saved immediately so the subsequent /users/me call
// includes the Bearer header.
export function useLoginMutation() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (req: LoginRequest) => {
      const data = await api.auth.login(req);
      useAuthStore.getState().login(data.jwt);
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== QK.AUTH_ME[0] });
      const user = await api.users.me();
      queryClient.setQueryData(QK.AUTH_ME, user);
      return user;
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
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== QK.AUTH_ME[0] });
      const user = await api.users.me();
      queryClient.setQueryData(QK.AUTH_ME, user);
      return user;
    },
  });
}

export function useRegisterMutation() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (req: RegisterRequest) => {
      await api.auth.register(req);
      const data = await api.auth.login({
        usernameOrEmail: req.email,
        password: req.password,
      });
      useAuthStore.getState().login(data.jwt);
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== QK.AUTH_ME[0] });
      const user = await api.users.me();
      queryClient.setQueryData(QK.AUTH_ME, user);
      return user;
    },
  });
}
