// Umi runtime configuration
import { SelectLang } from '@umijs/max';
import React from 'react';
import UserMenu from './components/UserMenu';
import { AppThemeProvider } from './theme/AppThemeProvider';
import {
  devHeaders,
  devRequestInterceptor,
  normalizeAuthError,
  unwrapEnvelope,
} from './services/transport';

/**
 * Layout plugin runtime configuration.
 *
 * rightContentRender includes both SelectLang (language switcher) and
 * UserMenu. In 'side' layout mode, ProLayout places rightContentRender
 * in the sidebar bottom area — not the Header.
 */
export const layout = ({ initialState }: { initialState: any }) => ({
  rightContentRender: () => (
    <>
      <SelectLang />
      <UserMenu initialState={initialState} />
    </>
  ),
});

/**
 * Wrap the whole app in the shared theme provider: ConfigProvider injects the
 * global Design Tokens, and AntApp makes App.useApp() return the real
 * { message, modal, notification } APIs. The same provider is used by the
 * component-test render helper so tests run in the identical theme.
 */
export function rootContainer(container: React.ReactNode) {
  return <AppThemeProvider>{container}</AppThemeProvider>;
}

export const request = {
  timeout: 10000,
  errorConfig: {
    errorThrower() {
      // Disable default error throwing - we handle errors in components
    },
    errorHandler(error: any) {
      // Ticket #115: 401/403 classification lives in the transport seam;
      // app.tsx only wires the UI consequence Umi requires here. The
      // seam uses the same classifier for apiRequest and for envelopes.
      const problem = normalizeAuthError(error);
      if (problem.kind === 'unauthorized') {
        // The JWT expired or is missing — re-authenticate instead of
        // leaving the user on a page whose every API call silently fails.
        if (typeof window !== 'undefined' && !window.location.pathname.startsWith('/login')) {
          window.location.href = '/login';
        }
        return;
      }
      if (problem.kind === 'forbidden') {
        console.warn('Auth forbidden:', problem.status);
        return;
      }
      console.warn('Request error:', problem.message);
    },
  },
  // One interceptor from the shared seam: the dev header is profile-gated
  // and error handling is no longer suppressed with skipErrorHandler.
  requestInterceptors: [devRequestInterceptor],
  responseInterceptors: [],
};

export async function getInitialState(): Promise<{
  currentUser?: API.CurrentUser;
}> {
  try {
    // Same identity module as every other request: in production the
    // dev header is absent regardless of a stale localStorage marker.
    const headers = devHeaders({ Accept: 'application/json' });
    const res = await fetch('/api/v1/auth/me', { headers, credentials: 'include' });
    // A 401 means the JWT is missing/expired. Treat that as "not logged
    // in" rather than as a successful response with a malformed payload;
    // returning {} leaves currentUser undefined for the access plugin.
    if (res.status === 401) {
      return {};
    }
    // R<T> unwrapping is owned by the transport seam, not this page.
    const currentUser = unwrapEnvelope<API.CurrentUser>(await res.json());
    return { currentUser };
  } catch {
    return {};
  }
}

/**
 * Logout has been moved to src/utils/auth.ts. Umi treats every top-level
 * export of app.tsx as a plugin key — exporting a function named
 * `logout` triggers "register failed, invalid key logout" at boot.
 */
