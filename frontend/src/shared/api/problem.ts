/**
 * RFC 9457 problem details returned by the backend as
 * `application/problem+json`.
 */
export type ApiProblem = {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  traceId?: string;
  errors?: Array<{ field: string; message: string }>;
};

/**
 * Extract a ProblemDetail from an Axios-style error without importing Axios.
 * Returns undefined for non-problem bodies; callers should fall back to a
 * generic message.
 */
export function getApiProblem(error: unknown): ApiProblem | undefined {
  if (typeof error !== 'object' || error === null) return undefined;
  const response = (error as { response?: { data?: unknown } }).response;
  const data = response?.data;
  if (typeof data !== 'object' || data === null) return undefined;
  const candidate = data as ApiProblem;
  return typeof candidate.type === 'string' && candidate.type.length > 0 ? candidate : undefined;
}
