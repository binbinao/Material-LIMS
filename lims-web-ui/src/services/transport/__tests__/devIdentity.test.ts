import {
  DEV_USER_HEADER,
  DEV_USER_STORAGE_KEY,
  DEFAULT_DEV_USER,
  DEV_USER_MAP,
  devIdentityEnabled,
  currentDevUser,
  setDevIdentity,
  devHeaders,
  clearDevIdentity,
} from '../devIdentity';

/**
 * Ticket #115 / spec #105: the client dev-identity contract is one module in
 * the shared transport seam. These tests assert the observable contract —
 * profile gating, the default alias, and alignment with the server-side
 * DevAuthFilter mapping — without reaching into implementation details.
 */
describe('transport/devIdentity', () => {
  const originalNodeEnv = process.env.NODE_ENV;

  beforeEach(() => {
    window.localStorage.clear();
    (process.env as { NODE_ENV?: string }).NODE_ENV = 'test';
  });

  afterAll(() => {
    (process.env as { NODE_ENV?: string }).NODE_ENV = originalNodeEnv;
  });

  describe('profile gate', () => {
    it('is enabled outside production and disabled in production', () => {
      (process.env as { NODE_ENV?: string }).NODE_ENV = 'development';
      expect(devIdentityEnabled()).toBe(true);
      (process.env as { NODE_ENV?: string }).NODE_ENV = 'production';
      expect(devIdentityEnabled()).toBe(false);
    });

    it('never emits the dev header in production, even with a stale marker', () => {
      window.localStorage.setItem(DEV_USER_STORAGE_KEY, 'admin');
      (process.env as { NODE_ENV?: string }).NODE_ENV = 'production';

      expect(devHeaders({ Accept: 'application/json' })).toEqual({
        Accept: 'application/json',
      });
      expect(devHeaders({ [DEV_USER_HEADER]: 'admin' })).not.toHaveProperty(
        DEV_USER_HEADER,
      );
    });

    it('does not report a stored dev user in production', () => {
      window.localStorage.setItem(DEV_USER_STORAGE_KEY, 'manager');
      (process.env as { NODE_ENV?: string }).NODE_ENV = 'production';
      expect(currentDevUser()).toBeNull();
    });
  });

  describe('dev contract', () => {
    it('defaults to the requester alias before any dev login', () => {
      expect(currentDevUser()).toBeNull();
      expect(devHeaders()).toEqual({ [DEV_USER_HEADER]: DEFAULT_DEV_USER });
      expect(DEFAULT_DEV_USER).toBe('requester');
    });

    it('preserves an explicitly supplied dev alias', () => {
      expect(devHeaders({ [DEV_USER_HEADER]: 'engineer', Accept: 'application/json' })).toEqual({
        [DEV_USER_HEADER]: 'engineer',
        Accept: 'application/json',
      });
    });

    it('uses the stored alias once a dev login set it', () => {
      setDevIdentity('tech');
      expect(currentDevUser()).toBe('tech');
      expect(devHeaders()).toEqual({ [DEV_USER_HEADER]: 'tech' });
    });

    it('clears the stored alias through one interface', () => {
      setDevIdentity('manager');
      clearDevIdentity();
      expect(currentDevUser()).toBeNull();
      expect(window.localStorage.getItem(DEV_USER_STORAGE_KEY)).toBeNull();
    });

    it('mirrors the server DevAuthFilter alias, user id and role map', () => {
      expect(DEV_USER_MAP).toEqual({
        admin: { userId: 'user-admin-001', roles: 'ADMIN' },
        manager: { userId: 'user-manager-001', roles: 'MANAGER' },
        engineer: { userId: 'user-engineer-001', roles: 'ENGINEER' },
        tech: { userId: 'user-tech-001', roles: 'TECHNICIAN' },
        requester: { userId: 'user-requester-001', roles: 'REQUESTER' },
      });
    });
  });
});
