/**
 * Client dev-identity contract — part of the shared transport seam.
 *
 * Ticket #115 / spec #105: every client call site (request interceptor,
 * login, logout, /auth/me bootstrap) uses THIS module for the X-Dev-User
 * header and its cleanup. The alias -> (user id, roles) map mirrors the
 * server-side DevAuthFilter contract recorded in ADR-004; no cross-stack
 * npm package is introduced for this dev-only detail.
 *
 * Production never emits the header: `devHeaders()` drops any X-Dev-User
 * value (including a stale localStorage marker) when the profile gate is
 * closed, even though the server filter is already @Profile("dev").
 */

export const DEV_USER_HEADER = 'X-Dev-User';
export const DEV_USER_STORAGE_KEY = 'dev_user';
export const DEFAULT_DEV_USER = 'requester';

export type DevAlias = 'admin' | 'manager' | 'engineer' | 'tech' | 'requester';

export interface DevIdentity {
  userId: string;
  roles: string;
}

/** Aligned with lims-web DevAuthFilter.DEV_USERS (ADR-004). */
export const DEV_USER_MAP: Record<DevAlias, DevIdentity> = {
  admin: { userId: 'user-admin-001', roles: 'ADMIN' },
  manager: { userId: 'user-manager-001', roles: 'MANAGER' },
  engineer: { userId: 'user-engineer-001', roles: 'ENGINEER' },
  tech: { userId: 'user-tech-001', roles: 'TECHNICIAN' },
  requester: { userId: 'user-requester-001', roles: 'REQUESTER' },
};

/** DevAuthFilter fallback for an unknown alias — not a seeded DB row. */
export const DEV_FALLBACK_IDENTITY: DevIdentity = {
  userId: 'dev-user-0001',
  roles: 'ADMIN,MANAGER,ENGINEER,REQUESTER,TECHNICIAN',
};

export function resolveDevIdentity(alias?: string | null): DevIdentity {
  const key = (alias ?? '').toLowerCase() as DevAlias;
  return DEV_USER_MAP[key] ?? DEV_FALLBACK_IDENTITY;
}

/** Single profile gate for the client side; mirrors the Login dev form. */
export function devIdentityEnabled(): boolean {
  return process.env.NODE_ENV !== 'production';
}

function getStorage(): Storage | undefined {
  return typeof window !== 'undefined' ? window.localStorage : undefined;
}

/** The persisted alias, or null when unset / gated off. */
export function currentDevUser(): string | null {
  if (!devIdentityEnabled()) return null;
  return getStorage()?.getItem(DEV_USER_STORAGE_KEY) || null;
}

/** Persist the alias chosen by Dev Quick Login (no-op in production). */
export function setDevIdentity(alias: string): void {
  if (!devIdentityEnabled()) return;
  getStorage()?.setItem(DEV_USER_STORAGE_KEY, alias);
}

/** One cleanup interface used by logout, silentLogout, forceLogout and login. */
export function clearDevIdentity(): void {
  getStorage()?.removeItem(DEV_USER_STORAGE_KEY);
}

function toHeaderRecord(existing?: HeadersInit): Record<string, string> {
  if (!existing) return {};
  if (Array.isArray(existing)) {
    return existing.reduce<Record<string, string>>((acc, [key, value]) => {
      acc[key] = value;
      return acc;
    }, {});
  }
  if (typeof (existing as Headers).forEach === 'function') {
    const headers: Record<string, string> = {};
    (existing as Headers).forEach((value, key) => {
      headers[key] = value;
    });
    return headers;
  }
  return { ...(existing as Record<string, string>) };
}

/**
 * Headers to send for any API call. In production the dev header is always
 * absent, even if the caller supplied one or a stale marker remains. In dev
 * an explicit alias wins; otherwise the stored alias or DEFAULT_DEV_USER is
 * used so a fresh tab still maps to a seeded DB identity.
 */
export function devHeaders(existing?: HeadersInit): Record<string, string> {
  const headers = toHeaderRecord(existing);
  const devKey = Object.keys(headers).find(
    (key) => key.toLowerCase() === DEV_USER_HEADER.toLowerCase(),
  );
  const explicitAlias = devKey ? headers[devKey] : undefined;
  if (devKey) delete headers[devKey];

  if (!devIdentityEnabled()) return headers;

  return {
    ...headers,
    [DEV_USER_HEADER]: explicitAlias || currentDevUser() || DEFAULT_DEV_USER,
  };
}
