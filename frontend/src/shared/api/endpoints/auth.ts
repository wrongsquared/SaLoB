import { request } from '../http';
import {
  zLoginBody,
  zLoginResponse,
  zLoginWithGoogleBody,
  zLoginWithGoogleResponse,
  zRegisterBody,
  zRegisterResponse,
} from '../generated/user-service/zod.gen';
import type { GoogleLoginRequest, LoginRequest, LoginResponse, RegisterRequest } from '../types';

export const authApi = {
  login: (body: LoginRequest) =>
    request<LoginResponse>('/auth/login', {
      method: 'POST',
      body,
      bodySchema: zLoginBody,
      schema: zLoginResponse,
    }),

  register: (body: RegisterRequest) =>
    request<void>('/auth/register', {
      method: 'POST',
      body,
      bodySchema: zRegisterBody,
      schema: zRegisterResponse,
    }),

  google: (body: GoogleLoginRequest) =>
    request<LoginResponse>('/auth/google', {
      method: 'POST',
      body,
      bodySchema: zLoginWithGoogleBody,
      schema: zLoginWithGoogleResponse,
    }),
};
