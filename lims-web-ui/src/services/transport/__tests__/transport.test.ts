import {
  ApiTransportError,
  unwrapEnvelope,
  normalizeAuthError,
  apiRequest,
  devRequestInterceptor,
} from '../index';
import { DEV_USER_HEADER, DEV_USER_STORAGE_KEY } from '../devIdentity';

/**
 * Ticket #115 / spec #105: envelope unwrapping and 401/403 classification are
 * written once, in the transport seam. Consumers (including the Umi request
 * config and the typed commands that follow) observe the normalized result.
 */
describe('transport seam', () => {
  const originalNodeEnv = process.env.NODE_ENV;
  let fetchMock: jest.Mock;

  beforeEach(() => {
    window.localStorage.clear();
    (process.env as { NODE_ENV?: string }).NODE_ENV = 'test';
    fetchMock = jest.fn();
    (global as { fetch?: unknown }).fetch = fetchMock;
  });

  afterAll(() => {
    (process.env as { NODE_ENV?: string }).NODE_ENV = originalNodeEnv;
  });

  describe('R envelope', () => {
    it('returns data from a success envelope', () => {
      const data = { id: 'req-1' };
      expect(unwrapEnvelope({ code: 200, data, message: 'success' })).toBe(data);
    });

    it('normalizes non-200 envelopes into one typed error', () => {
      expect(() => unwrapEnvelope({ code: 401, data: null, message: 'expired' })).toThrow(
        ApiTransportError,
      );
      try {
        unwrapEnvelope({ code: 401, data: null, message: 'expired' });
      } catch (error) {
        expect(normalizeAuthError(error)).toMatchObject({
          kind: 'unauthorized',
          code: 401,
          message: 'expired',
        });
      }
      try {
        unwrapEnvelope({ code: 403, data: null, message: 'denied' });
      } catch (error) {
        expect(normalizeAuthError(error).kind).toBe('forbidden');
      }
      try {
        unwrapEnvelope({ code: 5001, data: null, message: 'boom' });
      } catch (error) {
        expect(normalizeAuthError(error).kind).toBe('business');
      }
    });
  });

  describe('401/403 normalization', () => {
    it('classifies Umi-style HTTP errors once', () => {
      expect(normalizeAuthError({ response: { status: 401 } }).kind).toBe('unauthorized');
      expect(normalizeAuthError({ response: { status: 403 } }).kind).toBe('forbidden');
      expect(normalizeAuthError({ response: { status: 500 }, message: 'oops' })).toMatchObject({
        kind: 'business',
        status: 500,
        message: 'oops',
      });
    });
  });

  describe('apiRequest', () => {
    it('unwraps the envelope and sends the dev header in dev', async () => {
      fetchMock.mockResolvedValue({
        status: 200,
        json: async () => ({ code: 200, data: { id: 'r-1' }, message: 'ok' }),
      });

      const result = await apiRequest<{ id: string }>('/api/v1/requests/r-1');

      expect(result).toEqual({ id: 'r-1' });
      expect(fetchMock).toHaveBeenCalledWith(
        '/api/v1/requests/r-1',
        expect.objectContaining({
          headers: expect.objectContaining({
            [DEV_USER_HEADER]: 'requester',
          }),
        }),
      );
    });

    it('never sends the dev header in production, even with a stale marker', async () => {
      window.localStorage.setItem(DEV_USER_STORAGE_KEY, 'admin');
      (process.env as { NODE_ENV?: string }).NODE_ENV = 'production';
      fetchMock.mockResolvedValue({
        status: 200,
        json: async () => ({ code: 200, data: 'ok', message: 'ok' }),
      });

      await apiRequest('/api/v1/auth/me', { headers: { [DEV_USER_HEADER]: 'admin' } });

      const [, init] = fetchMock.mock.calls[0];
      expect(init.headers).not.toHaveProperty(DEV_USER_HEADER);
      expect(init.headers).not.toHaveProperty('x-dev-user');
    });

    it('throws a normalized auth error on HTTP 401/403 without parsing the body', async () => {
      fetchMock.mockResolvedValue({ status: 401, json: jest.fn() });
      await expect(apiRequest('/api/v1/requests')).rejects.toMatchObject({
        kind: 'unauthorized',
        status: 401,
      });

      fetchMock.mockResolvedValue({ status: 403, json: jest.fn() });
      await expect(apiRequest('/api/v1/requests')).rejects.toMatchObject({
        kind: 'forbidden',
        status: 403,
      });
    });
  });

  describe('Umi request interceptor', () => {
    it('uses the shared dev header contract and stops suppressing error handling', () => {
      const config = { headers: { Accept: 'application/json' }, skipErrorHandler: true };
      const result = devRequestInterceptor(config);

      expect(result.headers).toEqual({
        Accept: 'application/json',
        [DEV_USER_HEADER]: 'requester',
      });
      expect(result).not.toHaveProperty('skipErrorHandler');
    });
  });
});
