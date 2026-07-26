// Test de wiring transversal (S-F0.8, `05 §S-F0.8`): un `useQuery` de TanStack cuyo
// GET responde 404/403/409/500 debe poder renderizar `<ErrorPage/>` con el código y
// la variante correctos vía `errorPageProps` (`api/client.ts`). El 409 tiene 2
// sub-casos — genérico y `pickupSpot` (`errorCode: PICKUP_SPOT_CONFLICT` en el body,
// `MissingPickupSpotExceptionMapper`, `01 §4.3`) — y solo el segundo debe resolver a
// la variante específica.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { QueryClient, QueryClientProvider, useQuery } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';

import { server } from '../test/setup';
import { client, errorPageProps } from '../api/client';
import { ErrorPage } from './ErrorPage';
// Side effect: inicializa el singleton i18next antes de que `ErrorPage` llame
// `useTranslation()` (ver `ErrorPage.test.tsx`). Se usa también para resolver los
// textos esperados sin asumir un idioma activo — jsdom detecta el idioma del
// browser (típicamente "en"), no necesariamente el `FALLBACK_LANGUAGE` ("es").
import i18n from '../i18n';

const PROBE_PATH = '/probe';

function Probe() {
  const { data, error } = useQuery({
    queryKey: ['probe'],
    queryFn: () => client.get(PROBE_PATH).then((r) => r.data as unknown),
  });

  if (error) {
    const props = errorPageProps(error);
    if (props) {
      return <ErrorPage {...props} />;
    }
    return <div data-testid="unmapped-error">unmapped</div>;
  }

  if (!data) {
    return <div data-testid="probe-loading">loading</div>;
  }

  return <div data-testid="probe-data">{JSON.stringify(data)}</div>;
}

function renderProbe(): void {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter>
        <Probe />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

afterEach(() => {
  cleanup();
});

describe('ErrorPage wiring via errorPageProps (S-F0.8)', () => {
  it('renders the generic ErrorPage for a 404', async () => {
    server.use(
      http.get('*/api/probe', () =>
        HttpResponse.json({ errorMessage: 'Not found', errorCode: null }, { status: 404 }),
      ),
    );

    renderProbe();

    await waitFor(() => expect(screen.getByTestId('error-page')).toBeInTheDocument());
    const page = screen.getByTestId('error-page');
    expect(page.dataset.code).toBe('404');
    expect(page.dataset.variant).toBeUndefined();
  });

  it('renders the generic ErrorPage for a 403', async () => {
    server.use(
      http.get('*/api/probe', () => HttpResponse.json({ errorMessage: 'Forbidden' }, { status: 403 })),
    );

    renderProbe();

    await waitFor(() => expect(screen.getByTestId('error-page')).toBeInTheDocument());
    const page = screen.getByTestId('error-page');
    expect(page.dataset.code).toBe('403');
    expect(page.dataset.variant).toBeUndefined();
  });

  it('renders the generic 409 ErrorPage when errorCode is not PICKUP_SPOT_CONFLICT', async () => {
    server.use(
      http.get('*/api/probe', () =>
        HttpResponse.json([{ errorMessage: 'El email ya está registrado.', errorCode: 'USER_EXISTS' }], {
          status: 409,
        }),
      ),
    );

    renderProbe();

    await waitFor(() => expect(screen.getByTestId('error-page')).toBeInTheDocument());
    const page = screen.getByTestId('error-page');
    expect(page.dataset.code).toBe('409');
    expect(page.dataset.variant).toBeUndefined();
    // The resolved heading now renders as the H2 (the H1 shows the numeric code, DS-01).
    expect(page.querySelector('h2')?.textContent).toBe(i18n.t('error.409.heading', { ns: 'errors' }));
  });

  it('renders the pickupSpot variant for a 409 with errorCode PICKUP_SPOT_CONFLICT', async () => {
    server.use(
      http.get('*/api/probe', () =>
        HttpResponse.json(
          { errorMessage: 'Product 5 has no active pickup spot', errorCode: 'PICKUP_SPOT_CONFLICT' },
          { status: 409 },
        ),
      ),
    );

    renderProbe();

    await waitFor(() => expect(screen.getByTestId('error-page')).toBeInTheDocument());
    const page = screen.getByTestId('error-page');
    expect(page.dataset.code).toBe('409');
    expect(page.dataset.variant).toBe('pickupSpot');
    // The resolved heading now renders as the H2 (the H1 shows the numeric code, DS-01).
    expect(page.querySelector('h2')?.textContent).toBe(
      i18n.t('error.409.pickupSpot.heading', { ns: 'errors' }),
    );
    expect(page.querySelector('p')?.textContent).toBe(i18n.t('error.409.pickupSpot.desc', { ns: 'errors' }));
    // La variante pickupSpot debe resolver a un texto DISTINTO del 409 genérico —
    // si esto falla, `errorPageProps`/`ErrorPage` está devolviendo la key default.
    expect(page.querySelector('h2')?.textContent).not.toBe(i18n.t('error.409.heading', { ns: 'errors' }));
  });

  it('renders the generic ErrorPage for a 500', async () => {
    server.use(
      http.get('*/api/probe', () => HttpResponse.json({ errorMessage: 'boom' }, { status: 500 })),
    );

    renderProbe();

    await waitFor(() => expect(screen.getByTestId('error-page')).toBeInTheDocument());
    expect(screen.getByTestId('error-page').dataset.code).toBe('500');
  });
});
