import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { QueryClient } from '@tanstack/react-query';
import { useAuthStore } from '@/stores/authStore';
import { api } from '../endpoints';
import { QK } from '../keys';
import type { GoogleLoginRequest, LoginRequest, RegisterRequest } from '../types';

async function finishLogin(queryClient: QueryClient) {
  try {
    const user = await api.users.me();
    queryClient.setQueryData(QK.AUTH_ME, user);
    return user;
  } catch (error) {
    useAuthStore.getState().logout();
    queryClient.removeQueries();
    throw error;
  }
}

function beginLogin(queryClient: QueryClient) {
  queryClient.removeQueries({ queryKey: QK.AUTH_ME });
  queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== QK.AUTH_ME[0] });
}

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
      beginLogin(queryClient);
      useAuthStore.getState().login(data.jwt);
      return finishLogin(queryClient);
    },
  });
}

export function useGoogleLoginMutation() {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (idToken: string) => {
      const body: GoogleLoginRequest = { idToken };
      const data = await api.auth.google(body);
      beginLogin(queryClient);
      useAuthStore.getState().login(data.jwt);
      return finishLogin(queryClient);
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
      beginLogin(queryClient);
      useAuthStore.getState().login(data.jwt);
      return finishLogin(queryClient);
    },
  });
}
