// RentsDashboardPage.test.tsx — S-F2.1 done-test (`05 §S-F2.1`).
//
// `GET /rents?role=&filter=&page=` is not modeled with real category filtering in the shared
// MSW handlers (`test/msw/handlers.ts`'s base handler only filters by `role`), so this file
// owns a small stateful in-memory rents fixture + its own `filter`-aware handler — same pattern
// `FavoritesPage.test.tsx` uses for `/users/{id}/favorites`. `locationHandlers` (read-only,
// `test/msw/handlers.ts`) covers `GET /locations` for the location-label resolution.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { locationHandlers } from '../../test/msw/handlers';
import { paginationHeaders } from '../../test/msw/fixtures';
import { ToastProvider } from '../../components/ToastProvider';
import { RENT_DASHBOARD_CATEGORY_BY_STATUS, RentDashboardCategory } from '../../lib/domain';
import type { RentStatus } from '../../lib/domain';
import { RentsDashboardPage } from './RentsDashboardPage';

interface TestRentDto {
  rentId: number;
  rentStatus: RentStatus;
  productId: number;
  productTitle: string;
  productImageIds: number[];
  location: string;
  otherUser: string;
  rentFrom: string;
  rentTo: string;
  priceAtRentTime: number;
  currency: string;
  finished: boolean;
  canReview?: boolean;
}

const PAGE_SIZE = 2;

const FILTER_TO_CATEGORY: Record<string, string> = {
  activas: RentDashboardCategory.ACTIVE,
  finalizadas: RentDashboardCategory.FINISHED,
  caducadas: RentDashboardCategory.EXPIRED,
  rechazadas: RentDashboardCategory.REJECTED,
};

const baseRents: TestRentDto[] = [
  {
    rentId: 1,
    rentStatus: 'PENDING',
    productId: 201,
    productTitle: 'Campera de esquí premium',
    productImageIds: [1],
    location: 'BARILOCHE',
    otherUser: 'Provider Uno',
    rentFrom: '2026-08-01',
    rentTo: '2026-08-05',
    priceAtRentTime: 100,
    currency: 'USD',
    finished: false,
  },
  {
    rentId: 2,
    rentStatus: 'APPROVED',
    productId: 202,
    productTitle: 'Antiparras de alta gama',
    productImageIds: [],
    location: 'USHUAIA',
    otherUser: 'Provider Dos',
    rentFrom: '2026-08-10',
    rentTo: '2026-08-12',
    priceAtRentTime: 50,
    currency: 'USD',
    finished: false,
  },
  {
    rentId: 3,
    rentStatus: 'PAYMENT_ACCEPTED',
    productId: 203,
    productTitle: 'Tabla de snowboard todo terreno',
    productImageIds: [],
    location: 'BARILOCHE',
    otherUser: 'Provider Tres',
    rentFrom: '2026-09-01',
    rentTo: '2026-09-10',
    priceAtRentTime: 200,
    currency: 'ARS',
    finished: false,
  },
  {
    rentId: 4,
    rentStatus: 'PAYMENT_ACCEPTED',
    productId: 204,
    productTitle: 'Botas de esquí talle 42',
    productImageIds: [],
    location: 'USHUAIA',
    otherUser: 'Provider Cuatro',
    rentFrom: '2026-01-01',
    rentTo: '2026-01-05',
    priceAtRentTime: 80,
    currency: 'USD',
    finished: true,
    canReview: true,
  },
  {
    rentId: 5,
    rentStatus: 'EXPIRED',
    productId: 205,
    productTitle: 'Casco con visor',
    productImageIds: [],
    location: 'BARILOCHE',
    otherUser: 'Provider Cinco',
    rentFrom: '2025-12-01',
    rentTo: '2025-12-05',
    priceAtRentTime: 30,
    currency: 'USD',
    finished: false,
  },
  {
    rentId: 6,
    rentStatus: 'REJECTED',
    productId: 206,
    productTitle: 'Bastones de trekking',
    productImageIds: [],
    location: 'BARILOCHE',
    otherUser: 'Provider Seis',
    rentFrom: '2025-11-01',
    rentTo: '2025-11-05',
    priceAtRentTime: 20,
    currency: 'USD',
    finished: false,
  },
  {
    rentId: 7,
    rentStatus: 'CANCELLED',
    productId: 207,
    productTitle: 'Guantes térmicos',
    productImageIds: [],
    location: 'BARILOCHE',
    otherUser: 'Provider Siete',
    rentFrom: '2025-11-10',
    rentTo: '2025-11-12',
    priceAtRentTime: 10,
    currency: 'USD',
    finished: false,
  },
  {
    rentId: 8,
    rentStatus: 'PAYMENT_CANCELLED',
    productId: 208,
    productTitle: 'Gafas de nieve polarizadas',
    productImageIds: [],
    location: 'BARILOCHE',
    otherUser: 'Provider Ocho',
    rentFrom: '2025-11-20',
    rentTo: '2025-11-22',
    priceAtRentTime: 15,
    currency: 'USD',
    finished: false,
  },
];

let rentsFixture: TestRentDto[] = [];

function rentsHandler() {
  return http.get('*/api/rents', ({ request }) => {
    const url = new URL(request.url);
    const filter = url.searchParams.get('filter') ?? 'activas';
    const category = FILTER_TO_CATEGORY[filter] ?? RentDashboardCategory.ACTIVE;
    const items = rentsFixture.filter(
      (rent) => RENT_DASHBOARD_CATEGORY_BY_STATUS[rent.rentStatus] === category,
    );
    const page = Math.max(1, Number.parseInt(url.searchParams.get('page') ?? '1', 10) || 1);
    const totalPages = Math.max(1, Math.ceil(items.length / PAGE_SIZE));
    const currentPage = Math.min(page, totalPages);
    const content = items.slice((currentPage - 1) * PAGE_SIZE, currentPage * PAGE_SIZE);
    const headers = paginationHeaders(request.url, currentPage, totalPages, items.length);
    return HttpResponse.json(content, { status: 200, headers });
  });
}

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPage(initialPath = '/dashboard/rents') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <Routes>
            <Route
              path="/dashboard/rents"
              element={
                <>
                  <LocationProbe />
                  <RentsDashboardPage />
                </>
              }
            />
          </Routes>
        </MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  setLanguage('es');
  rentsFixture = [...baseRents];
  server.use(rentsHandler(), ...locationHandlers);
});

afterEach(() => {
  cleanup();
});

describe('RentsDashboardPage', () => {
  it('renders the Activas tab grouped by status, with tab badge counts and a resolved location', async () => {
    renderPage();

    // Row titles are static i18n text and render before the fetch resolves — wait on the
    // dynamic product title instead, which only appears once the rents have loaded.
    await screen.findByText('Campera de esquí premium');
    expect(screen.getByText('Esperando aprobación')).toBeInTheDocument(); // row: pending
    expect(screen.getByText('Antiparras de alta gama')).toBeInTheDocument();
    expect(screen.getByText('Provider Uno')).toBeInTheDocument();
    expect(screen.getByText('Bariloche')).toBeInTheDocument(); // location resolved via GET /locations

    // Tab badges: activas=2, finalizadas=2, caducadas=1, rechazadas=3.
    const tabsNav = screen.getByRole('tablist');
    expect(within(tabsNav).getByText('Activas').closest('a')).toHaveTextContent('2');
    expect(within(tabsNav).getByText('Finalizadas').closest('a')).toHaveTextContent('2');
    expect(within(tabsNav).getByText('Caducadas').closest('a')).toHaveTextContent('1');
    expect(within(tabsNav).getByText('Rechazadas').closest('a')).toHaveTextContent('3');

    // Activas never paginates (only 2 items, well under PAGE_SIZE anyway).
    expect(screen.queryByRole('navigation', { name: 'Paginación' })).not.toBeInTheDocument();
  });

  it('buckets the Finalizadas tab into "Confirmadas y próximas" (finished=false) and "Completadas" (finished=true), with the review CTA only on the finished one', async () => {
    renderPage('/dashboard/rents?filter=finalizadas');

    // Row titles are static and render before the fetch resolves — wait on a product title.
    await screen.findByText('Tabla de snowboard todo terreno');
    const confirmedRow = screen.getByText('Confirmadas y próximas').closest('section')!;
    expect(within(confirmedRow).getByText('Tabla de snowboard todo terreno')).toBeInTheDocument();

    const completedRow = screen.getByText('Completadas').closest('section')!;
    expect(within(completedRow).getByText('Botas de esquí talle 42')).toBeInTheDocument();
    expect(within(completedRow).getByText('Dejar reseña')).toBeInTheDocument();

    // The confirmed-upcoming rent has no review CTA.
    expect(within(confirmedRow).queryByText('Dejar reseña')).not.toBeInTheDocument();
  });

  it('selecting a different tab resets page to 1 in the URL', async () => {
    // rechazadas = [Bastones de trekking, Guantes térmicos, Gafas de nieve polarizadas]
    // (fixture order 6/7/8); PAGE_SIZE=2 -> page 2 holds only the 3rd item.
    renderPage('/dashboard/rents?filter=rechazadas&page=2');
    await screen.findByText('Gafas de nieve polarizadas'); // page 2 of rechazadas

    fireEvent.click(screen.getByRole('tab', { name: /Activas/ }));

    await waitFor(() => {
      expect(screen.getByTestId('location-search').textContent).toBe('?filter=activas&page=1');
    });
    await screen.findByText('Campera de esquí premium');
  });

  it('changing page preserves the selected filter', async () => {
    renderPage('/dashboard/rents?filter=rechazadas');
    await screen.findByText('Bastones de trekking'); // page 1 (1st of 2 items)
    expect(screen.getByText('Guantes térmicos')).toBeInTheDocument(); // page 1 (2nd of 2 items)

    fireEvent.click(screen.getByRole('link', { name: 'Página siguiente' }));

    await waitFor(() => {
      expect(screen.getByTestId('location-search').textContent).toBe('?filter=rechazadas&page=2');
    });
    // Page 2's only item is unique to that page — its arrival (and page 1's item leaving)
    // proves real page-2 data loaded, not `keepPreviousData` still showing page 1.
    await screen.findByText('Gafas de nieve polarizadas');
    expect(screen.queryByText('Bastones de trekking')).not.toBeInTheDocument();
  });

  it('renders EmptyState with the "Ver catálogo" CTA and no tabs content/pagination when the whole dashboard has zero rents', async () => {
    rentsFixture = [];
    renderPage();

    await screen.findByText('No hay reservas');
    expect(screen.getByText('No encontramos reservas con los filtros seleccionados.')).toBeInTheDocument();
    const cta = screen.getByRole('link', { name: 'Explorar catálogo' });
    expect(cta).toHaveAttribute('href', '/products');

    expect(document.querySelector('.dashboard-row')).not.toBeInTheDocument();
    expect(screen.queryByRole('navigation', { name: 'Paginación' })).not.toBeInTheDocument();
  });

  it('shows a "no rentals for this filter" EmptyState (no CTA) for a flat tab with zero matches, while other tabs still have rentals', async () => {
    rentsFixture = baseRents.filter((rent) => rent.rentStatus !== 'EXPIRED');
    renderPage('/dashboard/rents?filter=caducadas');

    await screen.findByText('No hay reservas');
    expect(screen.getByText('No encontramos reservas con los filtros seleccionados.')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Explorar catálogo' })).not.toBeInTheDocument();
  });

  it('renders an ErrorPage instead of the empty state when the content fetch fails (DS-02)', async () => {
    server.use(http.get('*/api/rents', () => HttpResponse.json({ message: 'boom' }, { status: 500 })));
    renderPage();

    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '500');
    expect(screen.queryByText('No hay reservas')).not.toBeInTheDocument();
  });

  it('shows the rentStateError flash as a toast exactly once and strips the query param from the URL', async () => {
    renderPage('/dashboard/rents?rentStateError=true');

    await screen.findByText('Esta acción ya no está disponible para el estado actual de la reserva.');

    await waitFor(() => {
      expect(screen.getByTestId('location-search').textContent).toBe('');
    });
  });
});
