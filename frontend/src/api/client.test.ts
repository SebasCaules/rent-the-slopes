// Test de refresh-by-retry (N0-5): un 401 con errorCode TOKEN_EXPIRED dispara UN refresh
// (POST /auth con Authorization: Bearer <refreshToken>) y reintenta el request original una
// sola vez; un 403 nunca dispara refresh. La implementación real de `refreshTokens()` vive en
// `auth/authApi.ts` y se registra en `auth/refresh` como side effect de su import (S-D.2) — acá
// solo hace falta importar el módulo para que quede registrada antes de que corran los tests.
//
// Sin JSX (archivo `.ts`, no `.tsx`): los componentes se arman con `React.createElement`.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { createElement } from 'react';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { QueryClient, QueryClientProvider, useQuery } from '@tanstack/react-query';

import { server } from '../test/setup';
import { client } from './client';
import { clear as clearTokens, getAccess, getRefresh, setAccess, setRefresh } from '../auth/tokenStore';
import '../auth/authApi';

const INITIAL_ACCESS_TOKEN = 'initial-access-token';
const INITIAL_REFRESH_TOKEN = 'initial-refresh-token';
const NEW_ACCESS_TOKEN = 'new-access-token';
const NEW_REFRESH_TOKEN = 'new-refresh-token';
const FIXED_PRODUCTS = ['ski-pack', 'snowboard'];

function ProductsProbe() {
  const { data, isError } = useQuery({
    queryKey: ['products'],
    queryFn: () => client.get('/products').then((r) => r.data as string[]),
  });

  if (isError) {
    return createElement('div', { 'data-testid': 'probe-error' }, 'error');
  }
  if (!data) {
    return createElement('div', { 'data-testid': 'probe-loading' }, 'loading');
  }
  return createElement(
    'ul',
    { 'data-testid': 'probe-list' },
    data.map((item) => createElement('li', { key: item }, item)),
  );
}

function renderProbe(): void {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    createElement(QueryClientProvider, {
      client: queryClient,
      children: createElement(ProductsProbe),
    }),
  );
}

describe('client refresh-by-retry (N0-5)', () => {
  beforeEach(() => {
    clearTokens();
    setAccess(INITIAL_ACCESS_TOKEN);
    setRefresh(INITIAL_REFRESH_TOKEN);
  });

  afterEach(() => {
    cleanup();
    clearTokens();
  });

  it('refreshes once on a 401 TOKEN_EXPIRED and retries the original request', async () => {
    let productsGetCount = 0;
    let authPostCount = 0;
    let authAuthorizationHeader: string | null = null;

    server.use(
      http.get('*/api/products', () => {
        productsGetCount += 1;
        if (productsGetCount === 1) {
          return HttpResponse.json(
            [{ errorMessage: 'expired', errorCode: 'TOKEN_EXPIRED' }],
            { status: 401 },
          );
        }
        return HttpResponse.json(FIXED_PRODUCTS, { status: 200 });
      }),
      http.post('*/api/auth', ({ request }) => {
        authPostCount += 1;
        authAuthorizationHeader = request.headers.get('authorization');
        return new HttpResponse(null, {
          status: 200,
          headers: {
            'x-access-token': NEW_ACCESS_TOKEN,
            'x-refresh-token': NEW_REFRESH_TOKEN,
          },
        });
      }),
    );

    renderProbe();

    await waitFor(() => expect(screen.getByTestId('probe-list')).toBeInTheDocument());

    expect(screen.getByText('ski-pack')).toBeInTheDocument();
    expect(screen.getByText('snowboard')).toBeInTheDocument();

    // (a) primer GET -> 401, (b) refresh via POST /auth, (c) retry GET -> 200.
    expect(productsGetCount).toBe(2);
    // (d) exactamente 1 llamada a /auth — sin loop.
    expect(authPostCount).toBe(1);
    expect(authAuthorizationHeader).toBe(`Bearer ${INITIAL_REFRESH_TOKEN}`);

    // Ambos tokens quedaron rotados en el store tras el refresh.
    expect(getAccess()).toBe(NEW_ACCESS_TOKEN);
    expect(getRefresh()).toBe(NEW_REFRESH_TOKEN);
  });

  it('does not refresh on a 403 (never retries)', async () => {
    let productsGetCount = 0;
    let authPostCount = 0;

    server.use(
      http.get('*/api/products', () => {
        productsGetCount += 1;
        return HttpResponse.json([{ errorMessage: 'forbidden' }], { status: 403 });
      }),
      http.post('*/api/auth', () => {
        authPostCount += 1;
        return new HttpResponse(null, { status: 200 });
      }),
    );

    renderProbe();

    await waitFor(() => expect(screen.getByTestId('probe-error')).toBeInTheDocument());

    expect(productsGetCount).toBe(1);
    expect(authPostCount).toBe(0);
  });

  it('does not loop when the retried request is still 401 (propagates instead of refreshing again)', async () => {
    let productsGetCount = 0;
    let authPostCount = 0;

    server.use(
      // Every request keeps returning 401, even the retried one — the `_retried`
      // guard on the request config must stop it from refreshing a second time.
      http.get('*/api/products', () => {
        productsGetCount += 1;
        return HttpResponse.json(
          [{ errorMessage: 'still expired', errorCode: 'TOKEN_EXPIRED' }],
          { status: 401 },
        );
      }),
      http.post('*/api/auth', () => {
        authPostCount += 1;
        return new HttpResponse(null, {
          status: 200,
          headers: {
            'x-access-token': NEW_ACCESS_TOKEN,
            'x-refresh-token': NEW_REFRESH_TOKEN,
          },
        });
      }),
    );

    renderProbe();

    await waitFor(() => expect(screen.getByTestId('probe-error')).toBeInTheDocument());

    // (a) initial GET -> 401, (b) refresh, (c) retried GET -> 401 again -> propagates.
    expect(productsGetCount).toBe(2);
    // Exactly one refresh attempt — no infinite loop chasing a request that keeps failing.
    expect(authPostCount).toBe(1);
  });

  it('single-flights concurrent 401s: two parallel requests trigger exactly one refresh POST (SEC-01)', async () => {
    let productsGetCount = 0;
    let authPostCount = 0;

    server.use(
      http.get('*/api/products', () => {
        productsGetCount += 1;
        // The first two GETs are the two original (concurrent) requests — both
        // 401. Anything after that is a retry, which must succeed.
        if (productsGetCount <= 2) {
          return HttpResponse.json(
            [{ errorMessage: 'expired', errorCode: 'TOKEN_EXPIRED' }],
            { status: 401 },
          );
        }
        return HttpResponse.json(FIXED_PRODUCTS, { status: 200 });
      }),
      http.post('*/api/auth', async () => {
        authPostCount += 1;
        // Small artificial delay so both concurrent 401s have a chance to call
        // refreshTokens() while the first refresh is still in flight — this is
        // exactly the race single-flight has to survive, not just an accident
        // of scheduling.
        await new Promise((resolve) => setTimeout(resolve, 10));
        return new HttpResponse(null, {
          status: 200,
          headers: {
            'x-access-token': NEW_ACCESS_TOKEN,
            'x-refresh-token': NEW_REFRESH_TOKEN,
          },
        });
      }),
    );

    const [res1, res2] = await Promise.all([client.get('/products'), client.get('/products')]);

    expect(res1.status).toBe(200);
    expect(res2.status).toBe(200);
    // Exactly one refresh POST despite two concurrent 401s — no double-refresh
    // racing against the backend's single-use/rotating refresh token.
    expect(authPostCount).toBe(1);
    expect(getAccess()).toBe(NEW_ACCESS_TOKEN);
    expect(getRefresh()).toBe(NEW_REFRESH_TOKEN);
  });

  it('clears tokenStore and propagates the original 401 when the refresh itself fails (SEC-02)', async () => {
    server.use(
      http.get('*/api/products', () => {
        return HttpResponse.json(
          [{ errorMessage: 'expired', errorCode: 'TOKEN_EXPIRED' }],
          { status: 401 },
        );
      }),
      http.post('*/api/auth', () => {
        // The refresh token itself is invalid/expired — a DIFFERENT error than
        // the original 401, so the test can tell which one the caller receives.
        return HttpResponse.json([{ errorMessage: 'refresh inválido', errorCode: 'REFRESH_INVALID' }], {
          status: 400,
        });
      }),
    );

    await expect(client.get('/products')).rejects.toMatchObject({
      response: {
        status: 401,
        data: [{ errorCode: 'TOKEN_EXPIRED' }],
      },
    });

    // Old tokens must not linger — otherwise every future request 401s again,
    // refreshes again, and fails again, forever.
    expect(getAccess()).toBeNull();
    expect(getRefresh()).toBeNull();
  });
});
