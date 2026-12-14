/**
 * Shared transport seam (ticket #115 / spec #105).
 *
 * One place owns the R<T> envelope contract, the 401/403 normalization and
 * the dev-identity header gate. The Umi `request` config in app.tsx uses
 * `devRequestInterceptor` + `normalizeAuthError`; direct fetches use
 * `apiRequest`; later typed per-aggregate commands build on the same seam.
 * Nothing here depends on Umi or on a specific page.
 */

import { devHeaders } from './devIdentity';

export type TransportErrorKind = 'unauthorized' | 'forbidden' | 'business' | 'network';

export interface NormalizedTransportError {
  kind: TransportErrorKind;
  status?: number;
  code?: number;
  message: string;
}

function kindForCode(code?: number): TransportErrorKind {
  if (code === 401) return 'unauthorized';
  if (code === 403) return 'forbidden';
  return 'business';
}

/** One error type for every failure observed at the transport seam. */
export class ApiTransportError extends Error implements NormalizedTransportError {
  readonly kind: TransportErrorKind;
  readonly status?: number;
  readonly code?: number;

  constructor(info: NormalizedTransportError) {
    super(info.message);
    this.name = 'ApiTransportError';
    this.kind = info.kind;
    this.status = info.status;
    this.code = info.code;
  }
}

/**
 * Classify any error reaching a consumer — an ApiTransportError from
 * `apiRequest`, an Umi error with `response.status`, or a plain Error —
 * so callers switch on `kind` instead of re-reading status codes.
 */
export function normalizeAuthError(error: unknown): NormalizedTransportError {
  if (error instanceof ApiTransportError) {
    return {
      kind: error.kind,
      status: error.status,
      code: error.code,
      message: error.message,
    };
  }
  const candidate = error as {
    response?: { status?: number };
    status?: number;
    code?: number;
    message?: string;
  };
  const status = candidate?.response?.status ?? candidate?.status;
  if (status === 401) {
    return { kind: 'unauthorized', status, message: candidate?.message || 'Unauthorized' };
  }
  if (status === 403) {
    return { kind: 'forbidden', status, message: candidate?.message || 'Forbidden' };
  }
  if (candidate?.code === 401 || candidate?.code === 403) {
    return {
      kind: kindForCode(candidate.code),
      code: candidate.code,
      message: candidate?.message || 'Request rejected',
    };
  }
  if (status !== undefined || candidate?.code !== undefined) {
    return {
      kind: 'business',
      status,
      code: candidate?.code,
      message: candidate?.message || 'Request failed',
    };
  }
  return { kind: 'network', message: candidate?.message || 'Unknown error' };
}

/** Unwrap the backend R<T> envelope once; a non-200 code is a typed error. */
export function unwrapEnvelope<T>(envelope: API.IApiResponse<T>): T {
  if (!envelope || typeof envelope.code !== 'number') {
    throw new ApiTransportError({ kind: 'network', message: 'Malformed API response' });
  }
  if (envelope.code !== 200) {
    throw new ApiTransportError({
      kind: kindForCode(envelope.code),
      code: envelope.code,
      message: envelope.message || `Request failed (${envelope.code})`,
    });
  }
  return envelope.data;
}

/**
 * Fetch-based entry point for callers that do not use Umi `request`.
 * Dev headers are added by `devHeaders` (gated), R<T> is unwrapped, and
 * HTTP 401/403 become normalized errors before any consumer sees them.
 */
export async function apiRequest<T>(url: string, init: RequestInit = {}): Promise<T> {
  const response = await fetch(url, {
    ...init,
    headers: devHeaders(init.headers),
    credentials: init.credentials ?? 'include',
  });

  if (response.status === 401 || response.status === 403) {
    throw new ApiTransportError({
      kind: response.status === 401 ? 'unauthorized' : 'forbidden',
      status: response.status,
      message: response.status === 401 ? 'Unauthorized' : 'Forbidden',
    });
  }

  let payload: API.IApiResponse<T>;
  try {
    payload = (await response.json()) as API.IApiResponse<T>;
  } catch {
    throw new ApiTransportError({
      kind: 'network',
      status: response.status,
      message: 'Invalid JSON response',
    });
  }
  return unwrapEnvelope<T>(payload);
}

/**
 * Umi request interceptor: merge headers through the single dev-identity
 * contract and stop setting `skipErrorHandler`, which used to suppress the
 * global 401/403 handler entirely.
 */
export function devRequestInterceptor<
  T extends { headers?: HeadersInit; skipErrorHandler?: boolean },
>(config: T): T & { headers: Record<string, string> } {
  const result: Record<string, unknown> = { ...config };
  delete result.skipErrorHandler;
  result.headers = devHeaders(config.headers);
  return result as T & { headers: Record<string, string> };
}

export { devHeaders } from './devIdentity';
