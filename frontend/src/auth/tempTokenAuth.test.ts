import { afterEach, describe, expect, it } from 'vitest';
import { http, HttpResponse } from 'msw';
import { server } from '../test/setup';
import { redeemTempToken, TempTokenExpiredError } from './tempTokenAuth';

const ACCESS_TOKEN = 'temp-access-789';
const REFRESH_TOKEN = 'temp-refresh-987';

afterEach(() => {
  localStorage.clear();
  sessionStorage.clear();
});

describe('redeemTempToken', () => {
  it('returns the token pair + userId and persists the tokens on 200', async () => {
    server.use(
      http.post('*/api/auth', ({ request }) => {
        const authHeader = request.headers.get('authorization');
        expect(authHeader).toBe(`Basic ${btoa('renter@example.com:reset-abc123')}`);
        return HttpResponse.json(
          { _links: { self: { href: '/api/users/7' } } },
          { status: 200, headers: { 'x-access-token': ACCESS_TOKEN, 'x-refresh-token': REFRESH_TOKEN } },
        );
      }),
    );

    const result = await redeemTempToken('renter@example.com', 'reset-abc123');

    expect(result).toEqual({ accessToken: ACCESS_TOKEN, refreshToken: REFRESH_TOKEN, userId: 7 });
    // Un token temporal nunca se persiste "recordado" — va a sessionStorage.
    expect(sessionStorage.getItem('rts-access-token')).toBe(ACCESS_TOKEN);
    expect(sessionStorage.getItem('rts-refresh-token')).toBe(REFRESH_TOKEN);
    expect(localStorage.getItem('rts-access-token')).toBeNull();
  });

  it('resolves userId to null when the response body has no _links.self.href', async () => {
    server.use(
      http.post('*/api/auth', () =>
        HttpResponse.json(
          {},
          { status: 200, headers: { 'x-access-token': ACCESS_TOKEN, 'x-refresh-token': REFRESH_TOKEN } },
        ),
      ),
    );

    const result = await redeemTempToken('renter@example.com', 'reset-abc123');

    expect(result.userId).toBeNull();
  });

  it('throws TempTokenExpiredError (not a generic Error) on 410', async () => {
    server.use(
      http.post('*/api/auth', () =>
        HttpResponse.json([{ errorMessage: 'Token expirado.', errorCode: 'TOKEN_EXPIRED' }], { status: 410 }),
      ),
    );

    let caught: unknown;
    try {
      await redeemTempToken('renter@example.com', 'reset-expired');
    } catch (error) {
      caught = error;
    }

    expect(caught).toBeInstanceOf(TempTokenExpiredError);
    expect(caught).toBeInstanceOf(Error);
    expect((caught as Error).name).toBe('TempTokenExpiredError');
    // Un 410 no debe dejar tokens viejos persistidos por error.
    expect(sessionStorage.getItem('rts-access-token')).toBeNull();
  });

  it('propagates a non-410 error as-is', async () => {
    server.use(http.post('*/api/auth', () => HttpResponse.json([{ errorMessage: 'Boom' }], { status: 500 })));

    let caught: unknown;
    try {
      await redeemTempToken('renter@example.com', 'reset-abc123');
    } catch (error) {
      caught = error;
    }

    expect(caught).not.toBeInstanceOf(TempTokenExpiredError);
  });
});
