import { ApiError } from './http';
import type { ProblemDetail } from './types';

/**
 * RFC 9457 problem details returned by the backend as
 * `application/problem+json`.
 */
export type ApiProblem = ProblemDetail;

/** Extract a ProblemDetail from an API error, if the server returned one. */
export function getApiProblem(error: unknown): ApiProblem | undefined {
  return error instanceof ApiError ? error.problem : undefined;
}
