import { afterEach, describe, expect, it } from 'vitest';
import { http, HttpResponse } from 'msw';
import { server } from '../test/setup';
import { login } from './authApi';
import { getAccess, getRefresh } from './tokenStore';

const ACCESS_TOKEN = 'access-token-123';
const REFRESH_TOKEN = 'refresh-token-456';

function authHandler() {
  return http.post('*/api/auth', ({ request }) => {
    const authHeader = request.headers.get('authorization');
    if (!authHeader?.startsWith('Basic ')) {
      return HttpResponse.json([{ errorMessage: 'Falta Basic auth.' }], { status: 401 });
    }
    return HttpResponse.json(
      {},
      {
        status: 200,
        headers: {
          // axios normaliza los headers de respuesta leídos a minúsculas —
          // MSW/undici hacen lo mismo, así que declararlos en minúsculas acá
          // es lo más representativo del caso real.
          'x-access-token': ACCESS_TOKEN,
          'x-refresh-token': REFRESH_TOKEN,
        },
      },
    );
  });
}

afterEach(() => {
  localStorage.clear();
  sessionStorage.clear();
});

describe('login', () => {
  it('persists tokens in localStorage when rememberMe=true', async () => {
    server.use(authHandler());

    await login('renter@example.com', 'secret', true);

    expect(getAccess()).toBe(ACCESS_TOKEN);
    expect(getRefresh()).toBe(REFRESH_TOKEN);
    expect(localStorage.getItem('rts-access-token')).toBe(ACCESS_TOKEN);
    expect(localStorage.getItem('rts-refresh-token')).toBe(REFRESH_TOKEN);
    expect(sessionStorage.getItem('rts-access-token')).toBeNull();
    expect(sessionStorage.getItem('rts-refresh-token')).toBeNull();
  });

  it('persists tokens in sessionStorage when rememberMe=false', async () => {
    server.use(authHandler());

    await login('renter@example.com', 'secret', false);

    expect(getAccess()).toBe(ACCESS_TOKEN);
    expect(getRefresh()).toBe(REFRESH_TOKEN);
    expect(sessionStorage.getItem('rts-access-token')).toBe(ACCESS_TOKEN);
    expect(sessionStorage.getItem('rts-refresh-token')).toBe(REFRESH_TOKEN);
    expect(localStorage.getItem('rts-access-token')).toBeNull();
    expect(localStorage.getItem('rts-refresh-token')).toBeNull();
  });

  it('sends the Authorization header as Basic base64(email:password), never plaintext', async () => {
    let capturedAuthHeader: string | null = null;
    server.use(
      http.post('*/api/auth', ({ request }) => {
        capturedAuthHeader = request.headers.get('authorization');
        return HttpResponse.json(
          {},
          { status: 200, headers: { 'x-access-token': ACCESS_TOKEN, 'x-refresh-token': REFRESH_TOKEN } },
        );
      }),
    );

    await login('renter@example.com', 'secret', true);

    expect(capturedAuthHeader).toBe(`Basic ${btoa('renter@example.com:secret')}`);
  });
});
