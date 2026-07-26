// ReceivedDashboardPage.test.tsx — S-F2.2 done-test (`05 §S-F2.2`).
//
// `GET /rents?role=provider&filter=&page=` isn't in the shared `handlers.ts` registry with the
// denormalized `RentData`-mirroring shape this screen expects (same situation as
// `GET /users/:id/history` in `HistoryPage.test.tsx`) — each test defines its own handler via
// `server.use(...)`, reusing `paginationHeaders` (from fixtures.ts) for a realistic `Link`/
// `X-Total-Count` response.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { locationHandlers, resetMockData } from '../../test/msw/handlers';
import { paginationHeaders } from '../../test/msw/fixtures';
import * as tokenStore from '../../auth/tokenStore';
import { ToastProvider } from '../../components/ToastProvider';
import { ReceivedDashboardPage } from './ReceivedDashboardPage';

const PROVIDER_ID = 2;

type FilterSlug = 'activas' | 'finalizadas' | 'caducadas' | 'rechazadas';

function LocationProbe() {
  const location = useLocation();
  return (
    <>
      <div data-testid="location-pathname">{location.pathname}</div>
      <div data-testid="location-search">{location.search}</div>
    </>
  );
}

function renderPage(initialPath = '/dashboard/received') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <Routes>
            <Route
              path="/dashboard/received"
              element={
                <>
                  <LocationProbe />
                  <ReceivedDashboardPage />
                </>
              }
            />
            {/* `/rents/:id` doesn't exist yet (S-F2.3) — stubbed here only so the "navigate on
                accept/reject" test can observe where the router actually went. */}
            <Route path="/rents/:id" element={<LocationProbe />} />
          </Routes>
        </MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function loginAsProvider(): void {
  tokenStore.setAccess(makeToken({ sub: 'provider@example.com', uid: PROVIDER_ID, roles: ['ROLE_USER'] }));
}

let nextRentId = 1;

/** Loose fixture — deliberately NOT typed against `ReceivedRentDto` so a test can smuggle in an
 * unmodeled field (e.g. `canReview`) to prove the screen ignores it regardless. */
function rentFixture(overrides: Record<string, unknown> = {}): Record<string, unknown> {
  return {
    rentId: nextRentId++,
    rentStatus: 'PENDING',
    productId: 101,
    productTitle: 'Tabla de snowboard Burton',
    productImageIds: [9001],
    location: 'BARILOCHE',
    otherUser: 'Juana Pérez',
    rentFrom: '2026-08-01',
    rentTo: '2026-08-05',
    priceAtRentTime: 15000,
    currency: 'ARS',
    finished: false,
    ...overrides,
  };
}

/** `GET /rents?role=provider&filter=&page=` — one array per filter slug, page-sliced like the real endpoint. */
function receivedRentsHandler(byFilter: Partial<Record<FilterSlug, Record<string, unknown>[]>>, pageSize = 10) {
  return http.get('*/api/rents', ({ request }) => {
    const url = new URL(request.url);
    const role = url.searchParams.get('role');
    const filter = url.searchParams.get('filter') as FilterSlug | null;
    const items = role === 'provider' && filter ? (byFilter[filter] ?? []) : [];
    const page = Number.parseInt(url.searchParams.get('page') ?? '1', 10) || 1;
    const totalCount = items.length;
    const totalPages = Math.max(1, Math.ceil(totalCount / pageSize));
    const currentPage = Math.min(Math.max(page, 1), totalPages);
    const start = (currentPage - 1) * pageSize;
    const content = items.slice(start, start + pageSize);
    return HttpResponse.json(content, {
      status: 200,
      headers: paginationHeaders(request.url, currentPage, totalPages, totalCount),
    });
  });
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  loginAsProvider();
  nextRentId = 1;
  server.use(...locationHandlers);
});

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('ReceivedDashboardPage', () => {
  it('shows the empty-state with a CTA to /publish when the provider has no rents in any tab', async () => {
    server.use(receivedRentsHandler({}));

    renderPage();

    await screen.findByText('No hay reservas');
    expect(screen.getByText('No encontramos reservas con los filtros seleccionados.')).toBeInTheDocument();
    const cta = screen.getByRole('link', { name: 'Publicar producto' });
    expect(cta).toHaveAttribute('href', '/publish');
  });

  it('groups Activas rents into the 4 fixed rows and shows per-tab badge counts', async () => {
    server.use(
      receivedRentsHandler({
        activas: [
          rentFixture({ rentStatus: 'PENDING', productTitle: 'Campera de esquí' }),
          rentFixture({ rentStatus: 'PAYMENT_PENDING', productTitle: 'Set de esquís' }),
        ],
        finalizadas: [],
        caducadas: [],
        rechazadas: [],
      }),
    );

    renderPage();

    await screen.findByText('Campera de esquí');
    // Row headings are `<h2>`s — disambiguates from the "Revisar pago" button text on the
    // PAYMENT_PENDING card itself, which reuses the exact same Spanish string.
    expect(screen.getByRole('heading', { name: 'Por aceptar' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Revisar pago' })).toBeInTheDocument();
    expect(screen.getByText('Set de esquís')).toBeInTheDocument();

    const activeTab = screen.getByRole('tab', { name: /Activas/ });
    expect(within(activeTab).getByText('2')).toBeInTheDocument();
    const rejectedTab = screen.getByRole('tab', { name: /Rechazadas/ });
    expect(within(rejectedTab).getByText('0')).toBeInTheDocument();
  });

  it('never renders a review CTA in this view, even for a finished rent that smuggles canReview:true', async () => {
    server.use(
      receivedRentsHandler({
        activas: [],
        finalizadas: [
          rentFixture({
            rentStatus: 'PAYMENT_ACCEPTED',
            finished: true,
            productTitle: 'Snowboard Burton',
            canReview: true,
          }),
        ],
        caducadas: [],
        rechazadas: [],
      }),
    );

    renderPage('/dashboard/received?filter=finalizadas');

    await screen.findByText('Snowboard Burton');
    expect(screen.getByText('Completadas')).toBeInTheDocument();
    expect(screen.queryByText('Dejar reseña')).not.toBeInTheDocument();
  });

  it('switching tabs resets receivedPage to 1 and swaps to the flat grid for Rechazadas', async () => {
    server.use(
      receivedRentsHandler({
        activas: [rentFixture({ rentStatus: 'PENDING', productTitle: 'Campera de esquí' })],
        finalizadas: [],
        caducadas: [],
        rechazadas: [rentFixture({ rentStatus: 'REJECTED', productTitle: 'Bastones de esquí' })],
      }),
    );

    renderPage('/dashboard/received?filter=activas&receivedPage=1');
    await screen.findByText('Campera de esquí');

    fireEvent.click(screen.getByRole('tab', { name: /Rechazadas/ }));

    await screen.findByText('Bastones de esquí');
    expect(screen.getByTestId('location-search').textContent).toBe('?filter=rechazadas&receivedPage=1');
  });

  it('accept/reject on a PENDING card navigate to /rents/{id} instead of mutating inline', async () => {
    server.use(
      receivedRentsHandler({
        activas: [rentFixture({ rentId: 42, rentStatus: 'PENDING', productTitle: 'Campera de esquí' })],
        finalizadas: [],
        caducadas: [],
        rechazadas: [],
      }),
    );

    renderPage();
    await screen.findByText('Campera de esquí');

    const titleLinks = screen.getAllByRole('link', { name: 'Campera de esquí' });
    expect(titleLinks[0]).toHaveAttribute('href', '/rents/42');

    fireEvent.click(screen.getByRole('button', { name: 'Aceptar' }));

    await waitFor(() => {
      expect(screen.getByTestId('location-pathname').textContent).toBe('/rents/42');
    });
  });

  it('renders an ErrorPage instead of the empty state when the content fetch fails (DS-02)', async () => {
    server.use(http.get('*/api/rents', () => HttpResponse.json({ message: 'boom' }, { status: 500 })));
    renderPage();

    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '500');
    expect(screen.queryByText('No hay reservas')).not.toBeInTheDocument();
  });

  it('paginates Finalizadas via the Link header while Activas never renders a pager', async () => {
    server.use(
      receivedRentsHandler(
        {
          activas: [rentFixture({ rentStatus: 'PENDING', productTitle: 'Solo un pendiente' })],
          finalizadas: [
            rentFixture({ rentStatus: 'PAYMENT_ACCEPTED', finished: true, productTitle: 'Producto viejo' }),
            rentFixture({ rentStatus: 'PAYMENT_ACCEPTED', finished: true, productTitle: 'Producto nuevo' }),
          ],
          caducadas: [],
          rechazadas: [],
        },
        1,
      ),
    );

    renderPage('/dashboard/received?filter=activas');
    await screen.findByText('Solo un pendiente');
    expect(screen.queryByRole('navigation', { name: 'Paginación' })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: /Finalizadas/ }));
    await screen.findByText('Producto viejo');
    expect(screen.queryByText('Producto nuevo')).not.toBeInTheDocument();

    const next = screen.getByRole('link', { name: 'Página siguiente' });
    fireEvent.click(next);

    await waitFor(() => {
      expect(screen.getByTestId('location-search').textContent).toBe('?filter=finalizadas&receivedPage=2');
    });
    await screen.findByText('Producto nuevo');
  });
});
