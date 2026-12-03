import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { z } from 'zod';
import { useAuthStore } from '@/stores/authStore';
import { ApiError, request } from './http';
import { queryClient } from './queryClient';

const fetchMock = vi.fn<typeof fetch>();

const BAD_REQUEST = {
  type: 'https://salob.local/problems/bad-request',
  title: 'Bad Request',
  status: 400,
  detail: 'Nope',
};

const UNAUTHORIZED = {
  type: 'https://salob.local/problems/unauthorized',
  title: 'Unauthorized',
  status: 401,
  detail: 'Session expired',
};

function jsonResponse(body: unknown, status = 200, contentType = 'application/json') {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'content-type': contentType },
  });
}

beforeEach(() => {
  localStorage.clear();
  useAuthStore.setState({ token: null, promptOpen: false });
  queryClient.clear();
  fetchMock.mockReset();
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe('request', () => {
  it('attaches the bearer token and parses ProblemDetail errors', async () => {
    useAuthStore.setState({ token: 'test-token' });
    fetchMock.mockResolvedValue(jsonResponse(BAD_REQUEST, 400, 'application/problem+json'));

    await expect(request('/eateries/1')).rejects.toMatchObject({
      status: 400,
      message: 'Nope',
      problem: { title: 'Bad Request', status: 400 },
    });

    const init = fetchMock.mock.calls[0][1] as RequestInit;
    expect(new Headers(init.headers).get('Authorization')).toBe('Bearer test-token');
  });

  it('logs out and clears queries on 401 when a token was sent', async () => {
    useAuthStore.setState({ token: 'test-token' });
    queryClient.setQueryData(['eateries'], { cached: true });
    fetchMock.mockResolvedValue(jsonResponse(UNAUTHORIZED, 401, 'application/problem+json'));

    await expect(request('/users/me')).rejects.toBeInstanceOf(ApiError);

    expect(useAuthStore.getState().token).toBeNull();
    expect(localStorage.getItem('auth_token')).toBeNull();
    expect(queryClient.getQueryData(['eateries'])).toBeUndefined();
  });

  it('does not wipe anonymous caches on a failed unauthenticated request', async () => {
    queryClient.setQueryData(['eateries'], { cached: true });
    fetchMock.mockResolvedValue(jsonResponse(UNAUTHORIZED, 401, 'application/problem+json'));

    await expect(request('/auth/login')).rejects.toMatchObject({ status: 401 });
    expect(queryClient.getQueryData(['eateries'])).toEqual({ cached: true });
  });

  it('rejects a response that does not match the generated schema', async () => {
    fetchMock.mockResolvedValue(jsonResponse({ unexpected: true }));

    await expect(request('/eateries/1', { schema: z.object({ ok: z.literal(true) }) })).rejects.toMatchObject({
      status: 200,
      message: 'Unexpected response shape from server',
    });
  });

  it('rejects an invalid request body before calling fetch', async () => {
    const bodySchema = z.object({ name: z.string().min(1) });

    await expect(request('/eateries', { method: 'POST', body: { name: '' }, bodySchema })).rejects.toMatchObject({
      status: 0,
      message: 'Invalid request payload',
    });

    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('returns undefined for 204 responses', async () => {
    fetchMock.mockResolvedValue(new Response(null, { status: 204 }));
    await expect(request('/eateries/1/report-closed', { method: 'POST' })).resolves.toBeUndefined();
  });

  it('maps a timeout to ApiError', async () => {
    vi.useFakeTimers();
    fetchMock.mockImplementation(
      (_input, init) =>
        new Promise<Response>((_resolve, reject) => {
          init?.signal?.addEventListener('abort', () => reject(init.signal?.reason), { once: true });
        }),
    );

    const pending = request('/slow', { timeoutMs: 10 });
    const assertion = expect(pending).rejects.toMatchObject({
      status: 0,
      message: 'Request timed out — backend may be unavailable',
    });
    await vi.advanceTimersByTimeAsync(10);
    await assertion;
  });
});
