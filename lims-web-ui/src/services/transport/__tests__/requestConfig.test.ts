import { request, getInitialState } from '@/app';
import { DEV_USER_HEADER, DEV_USER_STORAGE_KEY } from '../devIdentity';

/**
 * Ticket #115: the Umi request config and /auth/me bootstrap must consume
 * the shared seam, not re-implement header injection or R<T> unwrapping.
 */
describe('Umi request config uses the transport seam', () => {
  const originalNodeEnv = process.env.NODE_ENV;
  let interceptor: (config: any) => any;
  let errorHandler: (error: any) => void;
  let fetchMock: jest.Mock;

  beforeEach(() => {
    window.localStorage.clear();
    (process.env as { NODE_ENV?: string }).NODE_ENV = 'test';
    interceptor = (request.requestInterceptors as any[])[0];
    errorHandler = (request.errorConfig as any).errorHandler;
    fetchMock = jest.fn();
    (global as { fetch?: unknown }).fetch = fetchMock;
  });

  afterAll(() => {
    (process.env as { NODE_ENV?: string }).NODE_ENV = originalNodeEnv;
  });

  it('injects the default alias through the interceptor in dev and stops suppressing errors', () => {
    const result = interceptor({ headers: { Accept: 'application/json' }, skipErrorHandler: true });
    expect(result.headers).toEqual({
      Accept: 'application/json',
      [DEV_USER_HEADER]: 'requester',
    });
    expect(result).not.toHaveProperty('skipErrorHandler');
  });

  it('never injects the dev header at the interceptor in production', () => {
    window.localStorage.setItem(DEV_USER_STORAGE_KEY, 'admin');
    (process.env as { NODE_ENV?: string }).NODE_ENV = 'production';

    expect(interceptor({}).headers).not.toHaveProperty(DEV_USER_HEADER);
  });

  it('classifies auth errors through the seam rather than re-reading status codes', () => {
    const warn = jest.spyOn(console, 'warn').mockImplementation(() => undefined);
    errorHandler({ response: { status: 403 }, message: 'denied' });
    expect(warn).toHaveBeenCalledWith('Auth forbidden:', 403);
    warn.mockRestore();
  });

  it('bootstraps /auth/me with a gated header and unwraps the envelope', async () => {
    fetchMock.mockResolvedValue({
      status: 200,
      json: async () => ({ code: 200, data: { id: 'user-1' }, message: 'ok' }),
    });

    await expect(getInitialState()).resolves.toEqual({ currentUser: { id: 'user-1' } });
    expect(fetchMock.mock.calls[0][1].headers[DEV_USER_HEADER]).toBe('requester');
  });

  it('bootstraps without the dev header in production even with a stale marker', async () => {
    window.localStorage.setItem(DEV_USER_STORAGE_KEY, 'manager');
    (process.env as { NODE_ENV?: string }).NODE_ENV = 'production';
    fetchMock.mockResolvedValue({
      status: 200,
      json: async () => ({ code: 200, data: { id: 'user-1' }, message: 'ok' }),
    });

    await getInitialState();
    expect(fetchMock.mock.calls[0][1].headers).not.toHaveProperty(DEV_USER_HEADER);
  });
});
