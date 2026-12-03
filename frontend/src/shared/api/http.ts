import type { z } from 'zod';
import { useAuthStore } from '@/stores/authStore';
import { zProblemDetail } from './generated/user-service/zod.gen';
import { queryClient } from './queryClient';
import type { ProblemDetail } from './types';

const API_BASE = (import.meta.env.VITE_API_BASE_URL ?? '/api').replace(/\/$/, '');
const DEFAULT_TIMEOUT_MS = 10_000;

type QueryValue = string | number | boolean | null | undefined;

export interface RequestOptions<T> {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  query?: Record<string, QueryValue | readonly QueryValue[]>;
  body?: unknown;
  bodySchema?: z.ZodType<unknown>;
  schema?: z.ZodType<T>;
  signal?: AbortSignal;
  timeoutMs?: number;
}

export class ApiError extends Error {
  readonly status: number;
  readonly problem?: ProblemDetail;
  readonly body?: unknown;

  constructor(
    status: number,
    message: string,
    options: { problem?: ProblemDetail; body?: unknown; cause?: unknown } = {},
  ) {
    super(message, { cause: options.cause });
    this.name = 'ApiError';
    this.status = status;
    this.problem = options.problem;
    this.body = options.body;
  }
}

function buildUrl(path: string, query: RequestOptions<unknown>['query']): URL {
  const url = new URL(`${API_BASE}${path}`, window.location.origin);

  for (const [key, value] of Object.entries(query ?? {})) {
    if (value === undefined || value === null) continue;
    if (Array.isArray(value)) {
      for (const item of value) {
        if (item !== undefined && item !== null) url.searchParams.append(key, String(item));
      }
    } else {
      url.searchParams.set(key, String(value));
    }
  }

  return url;
}

function parseBody(raw: string, contentType: string | null): unknown {
  if (!raw) return undefined;
  if (contentType?.includes('json')) {
    try {
      return JSON.parse(raw);
    } catch {
      return raw;
    }
  }
  return raw;
}

function transportError(cause: unknown): ApiError {
  if (cause instanceof DOMException && cause.name === 'TimeoutError') {
    return new ApiError(0, 'Request timed out — backend may be unavailable', { cause });
  }
  if (cause instanceof DOMException && cause.name === 'AbortError') {
    return new ApiError(0, 'Request cancelled', { cause });
  }
  return new ApiError(0, 'Network error — backend may be unavailable', { cause });
}

export async function request<T = void>(path: string, options: RequestOptions<T> = {}): Promise<T> {
  const headers = new Headers({
    Accept: 'application/json, application/problem+json',
  });

  const token = useAuthStore.getState().token;
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  let body: BodyInit | undefined;
  if (options.body !== undefined) {
    try {
      const parsed = options.bodySchema ? options.bodySchema.parse(options.body) : options.body;
      body = JSON.stringify(parsed);
      headers.set('Content-Type', 'application/json');
    } catch (cause) {
      throw new ApiError(0, 'Invalid request payload', { cause });
    }
  }

  const controller = new AbortController();
  const timeout = setTimeout(
    () => controller.abort(new DOMException('Request timed out', 'TimeoutError')),
    options.timeoutMs ?? DEFAULT_TIMEOUT_MS,
  );
  const signal = options.signal ? AbortSignal.any([controller.signal, options.signal]) : controller.signal;

  try {
    let response: Response;
    try {
      response = await fetch(buildUrl(path, options.query), {
        method: options.method ?? 'GET',
        headers,
        body,
        signal,
      });
    } catch (cause) {
      throw transportError(cause);
    }

    let raw: string;
    try {
      raw = await response.text();
    } catch (cause) {
      throw transportError(cause);
    }

    const contentType = response.headers.get('content-type');
    const data = parseBody(raw, contentType);

    if (!response.ok) {
      let problem: ProblemDetail | undefined;
      if (contentType?.includes('application/problem+json')) {
        const parsed = zProblemDetail.safeParse(data);
        if (parsed.success) problem = parsed.data;
      }

      if (response.status === 401 && token) {
        useAuthStore.getState().logout();
        queryClient.removeQueries();
      }

      throw new ApiError(response.status, problem?.detail ?? problem?.title ?? `Request failed (${response.status})`, {
        problem,
        body: data,
      });
    }

    if (response.status === 204 || raw === '') {
      return undefined as T;
    }

    if (!options.schema) {
      return data as T;
    }

    try {
      return options.schema.parse(data);
    } catch (cause) {
      throw new ApiError(response.status, 'Unexpected response shape from server', { body: data, cause });
    }
  } finally {
    clearTimeout(timeout);
  }
}
