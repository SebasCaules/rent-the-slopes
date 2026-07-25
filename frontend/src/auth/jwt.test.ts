import { describe, expect, it } from 'vitest';
import { decodeJwtPayload, decodeRolesFromToken, decodeUserId, hasRole } from './jwt';

// JWT de prueba: header.payload.signature con `btoa` sobre JSON — sin firma
// real (este módulo nunca la valida). Mismo helper que
// `auth/ProtectedRoute.test.tsx` / `components/Navbar.test.tsx`.
function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

describe('decodeJwtPayload', () => {
  it('decodes a well-formed payload', () => {
    const token = makeToken({ sub: 'renter@example.com', uid: 7 });

    expect(decodeJwtPayload(token)).toEqual({ sub: 'renter@example.com', uid: 7 });
  });

  it('returns null when the token has no payload segment', () => {
    expect(decodeJwtPayload('only-header')).toBeNull();
  });

  it('returns null when the payload segment is not valid base64url JSON', () => {
    expect(decodeJwtPayload('header.not-valid-base64!!.sig')).toBeNull();
  });
});

describe('decodeRolesFromToken', () => {
  it('reads the primary `roles` array claim', () => {
    const token = makeToken({ roles: ['ROLE_ADMIN', 'ROLE_USER'] });

    expect(decodeRolesFromToken(token)).toEqual(['ROLE_ADMIN', 'ROLE_USER']);
  });

  it('falls back to a singular `role` string claim', () => {
    const token = makeToken({ role: 'ROLE_USER' });

    expect(decodeRolesFromToken(token)).toEqual(['ROLE_USER']);
  });

  it('falls back to a singular `role` array claim', () => {
    const token = makeToken({ role: ['ADMIN'] });

    expect(decodeRolesFromToken(token)).toEqual(['ADMIN']);
  });

  it('prefers `roles` over `role` when both are present', () => {
    const token = makeToken({ roles: ['ROLE_ADMIN'], role: 'ROLE_USER' });

    expect(decodeRolesFromToken(token)).toEqual(['ROLE_ADMIN']);
  });

  it('returns an empty array when neither claim is present', () => {
    const token = makeToken({ sub: 'renter@example.com' });

    expect(decodeRolesFromToken(token)).toEqual([]);
  });

  it('returns an empty array for a malformed token', () => {
    expect(decodeRolesFromToken('not-a-jwt')).toEqual([]);
  });
});

describe('hasRole', () => {
  it('matches a bare role name', () => {
    const token = makeToken({ roles: ['ADMIN'] });

    expect(hasRole(token, 'ADMIN')).toBe(true);
  });

  it('matches a ROLE_-prefixed role name', () => {
    const token = makeToken({ roles: ['ROLE_ADMIN'] });

    expect(hasRole(token, 'ADMIN')).toBe(true);
  });

  it('returns false when the role is absent', () => {
    const token = makeToken({ roles: ['ROLE_USER'] });

    expect(hasRole(token, 'ADMIN')).toBe(false);
  });
});

describe('decodeUserId', () => {
  it('decodes a numeric `uid` claim', () => {
    const token = makeToken({ uid: 42 });

    expect(decodeUserId(token)).toBe(42);
  });

  it('decodes a string `uid` claim', () => {
    const token = makeToken({ uid: '42' });

    expect(decodeUserId(token)).toBe(42);
  });

  it('returns null when `uid` is absent', () => {
    const token = makeToken({ sub: 'renter@example.com' });

    expect(decodeUserId(token)).toBeNull();
  });

  it('returns null when `uid` is not a finite number', () => {
    const token = makeToken({ uid: 'not-a-number' });

    expect(decodeUserId(token)).toBeNull();
  });

  it('returns null for a malformed token', () => {
    expect(decodeUserId('not-a-jwt')).toBeNull();
  });
});
