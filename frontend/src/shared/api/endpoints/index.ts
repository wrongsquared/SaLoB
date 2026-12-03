import { authApi } from './auth';
import { eateriesApi } from './eateries';
import { foodEntriesApi } from './foodEntries';
import { foodsApi } from './foods';
import { usersApi } from './users';

export const api = {
  auth: authApi,
  users: usersApi,
  eateries: eateriesApi,
  foods: foodsApi,
  foodEntries: foodEntriesApi,
};

export type { CreateEateryInput } from './eateries';
export type { VoteInput } from './foodEntries';
