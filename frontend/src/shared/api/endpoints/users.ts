import { request } from '../http';
import { zMeResponse } from '../generated/user-service/zod.gen';
import type { User } from '../types';

export const usersApi = {
  me: () => request<User>('/users/me', { schema: zMeResponse }),
};
