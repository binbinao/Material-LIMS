/**
 * Internal helpers for the typed aggregate commands. They only shape the
 * request; R<T> unwrapping, dev headers and 401/403 classification belong to
 * the shared transport seam and are deliberately not repeated here.
 */

/** Append defined filters as a query string, preserving the HTTP contract. */
export function withQuery(url: string, params?: object): string {
  if (!params) return url;
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') {
      search.set(key, String(value));
    }
  });
  const encoded = search.toString();
  return encoded ? `${url}?${encoded}` : url;
}

/** JSON request init for a command; no Content-Type when there is no body. */
export function jsonRequest(method: string, body?: unknown): RequestInit {
  const headers: Record<string, string> = { Accept: 'application/json' };
  const init: RequestInit = { method, headers };
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    init.body = JSON.stringify(body);
  }
  return init;
}
