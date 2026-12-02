import type { ApiProblem } from '@/shared/api/problem';

const BASE = 'https://salob.local/problems/';

const TYPES: Record<number, string> = {
  400: 'bad-request',
  401: 'unauthorized',
  403: 'forbidden',
  404: 'not-found',
  405: 'method-not-allowed',
  406: 'not-acceptable',
  409: 'conflict',
  415: 'unsupported-media-type',
  422: 'unprocessable-entity',
  429: 'too-many-requests',
  500: 'internal-error',
  503: 'service-unavailable',
  504: 'gateway-timeout',
};

const TITLES: Record<number, string> = {
  400: 'Bad Request',
  401: 'Unauthorized',
  403: 'Forbidden',
  404: 'Not Found',
  405: 'Method Not Allowed',
  406: 'Not Acceptable',
  409: 'Conflict',
  415: 'Unsupported Media Type',
  422: 'Unprocessable Entity',
  429: 'Too Many Requests',
  500: 'Internal Server Error',
  503: 'Service Unavailable',
  504: 'Gateway Timeout',
};

/** Build a ProblemDetail fixture for MSW without duplicating the URI tables. */
export function problem(
  status: number,
  detail: string,
  options: {
    type?: string;
    title?: string;
    instance?: string;
    traceId?: string;
    errors?: ApiProblem['errors'];
  } = {},
): ApiProblem {
  return {
    type: options.type ?? `${BASE}${TYPES[status] ?? 'error'}`,
    title: options.title ?? TITLES[status] ?? 'Error',
    status,
    detail,
    ...(options.instance ? { instance: options.instance } : {}),
    ...(options.traceId ? { traceId: options.traceId } : {}),
    ...(options.errors ? { errors: options.errors } : {}),
  };
}
