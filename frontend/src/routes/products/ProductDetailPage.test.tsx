// ProductDetailPage.test.tsx — S-F1.3 done-test (`05 §S-F1.3`).
//
// The MSW server starts EMPTY (`test/setup.ts`) — every test defines its own handlers for
// every endpoint this screen touches (`GET /products/:id`, `GET /products/:id/availability`,
// `GET /products/:id/quote`, `GET /reviews`, `GET /users/:id/favorites`, `POST /rents`,
// `POST /reports`, `PATCH`/`DELETE /products/:id`) — same "full control per scenario" pattern
// as `routes/products/ReplicateProductPage.test.tsx`.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { setLanguage } from '../../i18n';
import { AuthProvider } from '../../auth/AuthContext';
import * as tokenStore from '../../auth/tokenStore';
import { ToastProvider } from '../../components/ToastProvider';
import { ProductDetailPage } from './ProductDetailPage';

const PRODUCT_ID = 101;
const PROVIDER_ID = 2;
const RENTER_ID = 1;
const ADMIN_ID = 3;

const PRODUCT_TITLE = 'Campera de esquí premium';

interface PickupSpotFixture {
  id: number;
  userId: number;
  description: string;
  availabilityFrom: string | null;
  availabilityTo: string | null;
  _links: { self: { href: string } };
}

function makePickupSpot(overrides: Partial<PickupSpotFixture> = {}): PickupSpotFixture {
  return {
    id: 1,
    userId: PROVIDER_ID,
    description: 'Local en el centro de Bariloche',
    availabilityFrom: '09:00:00',
    availabilityTo: '18:00:00',
    _links: { self: { href: `/api/users/${PROVIDER_ID}/pickup-spots/1` } },
    ...overrides,
  };
}

function makeProduct(overrides: Record<string, unknown> = {}) {
  return {
    id: PRODUCT_ID,
    title: PRODUCT_TITLE,
    description: 'Campera impermeable y térmica, ideal para pistas exigentes.',
    location: 'BARILOCHE',
    condition: 'LIKE_NEW',
    size: 'M',
    brand: 'Rossignol',
    gender: 'UNISEX',
    category: 'JACKET',
    paymentPreference: 'BOTH',
    status: 'ACTIVE',
    createdAt: '2026-05-10T14:30:00',
    providerId: PROVIDER_ID,
    defaultPrice: { id: 1, priceFrom: '2020-01-01', priceTo: null, amount: 25, currency: 'USD' },
    effectivePrice: { id: 1, priceFrom: '2020-01-01', priceTo: null, amount: 25, currency: 'USD' },
    rating: 4.5,
    ratingCount: 12,
    imageIds: [9101, 9102],
    pickupSpots: [makePickupSpot()],
    _links: {
      self: { href: `/api/products/${PRODUCT_ID}` },
      provider: { href: `/api/users/${PROVIDER_ID}` },
      images: { href: `/api/products/${PRODUCT_ID}/images` },
      quote: { href: `/api/products/${PRODUCT_ID}/quote` },
      availability: { href: `/api/products/${PRODUCT_ID}/availability` },
    },
    ...overrides,
  };
}

function mockProduct(overrides: Record<string, unknown> = {}, headers: Record<string, string> = {}): void {
  server.use(
    http.get('*/api/products/:id', () => HttpResponse.json(makeProduct(overrides), { status: 200, headers })),
  );
}

function mockAvailability(overrides: Record<string, unknown> = {}): void {
  server.use(
    http.get('*/api/products/:id/availability', () =>
      HttpResponse.json(
        { paused: false, defaultPrice: 25, currency: 'USD', specialPrices: [], pausedRanges: [], ...overrides },
        { status: 200 },
      ),
    ),
  );
}

function mockReviews(items: unknown[] = []): void {
  server.use(
    http.get('*/api/reviews', () =>
      HttpResponse.json(items, { status: 200, headers: { 'X-Total-Count': String(items.length) } }),
    ),
  );
}

function mockFavorites(items: unknown[] = []): void {
  server.use(http.get('*/api/users/:id/favorites', () => HttpResponse.json(items, { status: 200 })));
}

function mockQuoteStatic(total: number, pricePerDay: number, days: number): void {
  server.use(
    http.get('*/api/products/:id/quote', ({ request }) => {
      const url = new URL(request.url);
      const from = url.searchParams.get('from') ?? '';
      const to = url.searchParams.get('to') ?? '';
      return HttpResponse.json(
        { total, segments: [{ from, to, pricePerDay, days, subtotal: total }] },
        { status: 200 },
      );
    }),
  );
}

/** JWT de prueba con el claim `uid`/`roles` — mismo patrón que `ReplicateProductPage.test.tsx`. */
function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function loginAs(userId: number, roles: string[] = ['ROLE_USER']): void {
  tokenStore.setAccess(makeToken({ sub: `user-${userId}@example.com`, uid: userId, roles }));
}

function renderPage(initialPath = `/products/${PRODUCT_ID}`) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <ToastProvider>
          <MemoryRouter initialEntries={[initialPath]}>
            <Routes>
              <Route path="/products/:id" element={<ProductDetailPage />} />
              <Route path="/login" element={<div data-testid="login-page" />} />
            </Routes>
          </MemoryRouter>
        </ToastProvider>
      </AuthProvider>
    </QueryClientProvider>,
  );
}

function dayButton(grid: Element, day: number): HTMLButtonElement {
  const numberSpan = within(grid as HTMLElement).getByText(String(day), {
    selector: '.calendar-picker__day-number',
  });
  return numberSpan.closest('button') as HTMLButtonElement;
}

/**
 * Selects [startDay, endDay] on the page-level calendar, two years ahead so every day is
 * unambiguously selectable. The page calendar renders `floating` (portaled to
 * `document.body`), so the grid is queried off the document, not the render `container`.
 */
function selectStableRange(startDay: number, endDay: number) {
  fireEvent.click(screen.getByRole('textbox', { name: 'Fechas de alquiler' }));
  fireEvent.click(screen.getByLabelText('Año siguiente'));
  fireEvent.click(screen.getByLabelText('Año siguiente'));
  const grid = document.querySelectorAll('.calendar-picker__grid')[0];
  fireEvent.click(dayButton(grid, startDay));
  fireEvent.click(dayButton(grid, endDay));
}

beforeEach(() => {
  setLanguage('es');
  tokenStore.clear();
});

afterEach(() => {
  cleanup();
});

describe('ProductDetailPage', () => {
  it('renders the average rating computed from the decorated response headers, not the raw body fields', async () => {
    mockProduct(
      { rating: 2, ratingCount: 2 },
      { 'X-Rent-Slopes-Average-Rating': '4.5', 'X-Rent-Slopes-Rating-Count': '12' },
    );
    mockAvailability();
    mockReviews([]);
    mockFavorites([]);

    renderPage();

    await screen.findByText(PRODUCT_TITLE);
    expect(screen.getByText('4.5')).toBeInTheDocument();
    expect(screen.queryByText('2.0')).not.toBeInTheDocument();
  });

  it('falls back to the raw body rating/ratingCount when the decorated headers are absent', async () => {
    mockProduct({ rating: 3.2, ratingCount: 7 });
    mockAvailability();
    mockReviews([]);
    mockFavorites([]);

    renderPage();

    await screen.findByText(PRODUCT_TITLE);
    expect(screen.getByText('3.2')).toBeInTheDocument();
  });

  it('changing the date range fetches a fresh quote per stable selection and discards a response for a superseded selection that resolves later', async () => {
    mockProduct();
    mockAvailability();
    mockReviews([]);
    mockFavorites([]);
    loginAs(RENTER_ID);

    let requestCount = 0;
    server.use(
      http.get('*/api/products/:id/quote', async ({ request }) => {
        requestCount += 1;
        const url = new URL(request.url);
        const from = url.searchParams.get('from') ?? '';
        const to = url.searchParams.get('to') ?? '';
        const isOlderSelection = from.endsWith('-05');
        // The OLDER selection resolves LATER than the newer one (inverted delays).
        await new Promise((resolve) => setTimeout(resolve, isOlderSelection ? 80 : 10));
        const total = isOlderSelection ? 100 : 250;
        return HttpResponse.json(
          { total, segments: [{ from, to, pricePerDay: total / 5, days: 5, subtotal: total }] },
          { status: 200 },
        );
      }),
    );

    renderPage();
    await screen.findByText(PRODUCT_TITLE);

    // First (older) selection: day 5 -> day 10. Wait for its (slow) request to actually be
    // dispatched and in-flight before superseding it — otherwise React/TanStack may batch both
    // selections before the first request ever reaches the network layer.
    selectStableRange(5, 10);
    await waitFor(() => expect(requestCount).toBeGreaterThanOrEqual(1));

    // Second (newer) selection, while the first one's slow response is still pending: day 20 -> day 25.
    selectStableRange(20, 25);

    await waitFor(() => expect(screen.getByText(/250\.00/)).toBeInTheDocument());
    // Give the older (slower) in-flight request time to resolve in the background.
    await new Promise((resolve) => setTimeout(resolve, 100));
    // The stale total must never have displaced the current selection's total.
    expect(screen.queryByText(/100\.00/)).not.toBeInTheDocument();
    expect(screen.getByText(/250\.00/)).toBeInTheDocument();
    expect(requestCount).toBeGreaterThanOrEqual(2);
  });

  it('with a single pickup spot, the reservation form sends that id without showing any selection control', async () => {
    mockProduct();
    mockAvailability();
    mockReviews([]);
    mockFavorites([]);
    mockQuoteStatic(125, 25, 5);
    loginAs(RENTER_ID);

    let postedBody: Record<string, unknown> | null = null;
    server.use(
      http.post('*/api/rents', async ({ request }) => {
        postedBody = (await request.json()) as Record<string, unknown>;
        return new HttpResponse(null, { status: 201, headers: { Location: '/api/rents/99' } });
      }),
    );

    renderPage();
    await screen.findByText(PRODUCT_TITLE);

    selectStableRange(5, 10);
    await screen.findByText(/125\.00/);

    fireEvent.click(screen.getByRole('button', { name: 'Solicitar reserva' }));

    const modal = await screen.findByRole('dialog', { name: 'Reservar producto' });
    expect(within(modal).queryByRole('radio')).not.toBeInTheDocument();
    expect(within(modal).getByText('Local en el centro de Bariloche')).toBeInTheDocument();

    fireEvent.click(within(modal).getByRole('button', { name: 'Confirmar solicitud' }));

    await waitFor(() => expect(postedBody).not.toBeNull());
    expect(postedBody).toMatchObject({ productId: PRODUCT_ID, pickupSpotId: 1 });
    await screen.findByText('¡Solicitud enviada!');
  });

  it('with multiple pickup spots, submitting without choosing one is rejected client-side (no POST fires)', async () => {
    mockProduct({
      pickupSpots: [
        makePickupSpot({ id: 1, description: 'Local en el centro de Bariloche' }),
        makePickupSpot({ id: 2, description: 'Depósito en Km 5', availabilityFrom: null, availabilityTo: null }),
      ],
    });
    mockAvailability();
    mockReviews([]);
    mockFavorites([]);
    mockQuoteStatic(125, 25, 5);
    loginAs(RENTER_ID);

    let postCount = 0;
    server.use(
      http.post('*/api/rents', () => {
        postCount += 1;
        return new HttpResponse(null, { status: 201, headers: { Location: '/api/rents/99' } });
      }),
    );

    renderPage();
    await screen.findByText(PRODUCT_TITLE);

    selectStableRange(5, 10);
    await screen.findByText(/125\.00/);

    fireEvent.click(screen.getByRole('button', { name: 'Solicitar reserva' }));
    const modal = await screen.findByRole('dialog', { name: 'Reservar producto' });
    expect(within(modal).getAllByRole('radio')).toHaveLength(2);

    fireEvent.click(within(modal).getByRole('button', { name: 'Confirmar solicitud' }));

    await screen.findByText('Elegí un punto de retiro.');
    expect(postCount).toBe(0);

    // Choosing one and retrying does send the request now.
    fireEvent.click(within(modal).getAllByRole('radio')[1]);
    fireEvent.click(within(modal).getByRole('button', { name: 'Confirmar solicitud' }));
    await waitFor(() => expect(postCount).toBe(1));
  });

  it('historical mode (non-active product, authenticated non-owner viewer) hides reserve/favorite/report/admin CTAs and shows the banner', async () => {
    mockProduct({ status: 'PAUSED' });
    mockAvailability();
    mockReviews([]);
    mockFavorites([]);
    loginAs(RENTER_ID);

    renderPage();

    await screen.findByText(PRODUCT_TITLE);
    expect(screen.getByText('Esta publicación ya no está disponible')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Solicitar reserva' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Guardar en favoritos' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Reportar producto' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Compartir' })).not.toBeInTheDocument();
  });

  it('the report flow only POSTs after confirming in the 2nd modal, and cancelling the confirmation preserves the typed input', async () => {
    mockProduct();
    mockAvailability();
    mockReviews([]);
    mockFavorites([]);
    mockQuoteStatic(0, 0, 0);
    loginAs(RENTER_ID);

    let postCount = 0;
    server.use(
      http.post('*/api/reports', () => {
        postCount += 1;
        return new HttpResponse(null, { status: 201, headers: { Location: '/api/reports/1' } });
      }),
    );

    renderPage();
    await screen.findByText(PRODUCT_TITLE);

    fireEvent.click(screen.getByRole('button', { name: 'Reportar producto' }));
    await screen.findByText('Reportar este producto');

    const submitBtn = screen.getByRole('button', { name: /Enviar reporte/ });
    expect(submitBtn).toBeDisabled();

    fireEvent.change(screen.getByLabelText(/Motivo/), { target: { value: 'SPAM_DUPLICATE' } });
    fireEvent.change(screen.getByLabelText('Comentarios (opcional)'), {
      target: { value: 'Parece un duplicado de otra publicación.' },
    });
    expect(submitBtn).not.toBeDisabled();

    fireEvent.click(submitBtn);

    // Confirmation step — the POST has NOT fired yet.
    await screen.findByText('¿Enviar el reporte?');
    expect(postCount).toBe(0);

    // Cancel -> back to the form, with the input intact.
    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));
    await screen.findByText('Reportar este producto');
    expect(screen.getByLabelText('Comentarios (opcional)')).toHaveValue(
      'Parece un duplicado de otra publicación.',
    );
    expect(postCount).toBe(0);

    // Retry and confirm this time.
    fireEvent.click(screen.getByRole('button', { name: /Enviar reporte/ }));
    await screen.findByText('¿Enviar el reporte?');
    fireEvent.click(screen.getByRole('button', { name: 'Sí, enviar reporte' }));

    await waitFor(() => expect(postCount).toBe(1));
    await screen.findByText('Reporte enviado');
  });

  it('toggles the favorite button and shows the corresponding toast', async () => {
    mockProduct();
    mockAvailability();
    mockReviews([]);
    mockFavorites([]);
    mockQuoteStatic(0, 0, 0);
    loginAs(RENTER_ID);

    server.use(
      http.post('*/api/users/:id/favorites', () => new HttpResponse(null, { status: 201 })),
    );

    renderPage();
    await screen.findByText(PRODUCT_TITLE);

    fireEvent.click(screen.getByRole('button', { name: 'Guardar en favoritos' }));
    await screen.findByText('Agregado a favoritos');
  });

  it('shows a section-scoped error for a failed reviews fetch, without failing the whole page (DS-02)', async () => {
    mockProduct();
    mockAvailability();
    mockFavorites([]);
    server.use(http.get('*/api/reviews', () => HttpResponse.json({ message: 'boom' }, { status: 500 })));

    renderPage();

    await screen.findByText(PRODUCT_TITLE);
    expect(screen.queryByTestId('error-page')).not.toBeInTheDocument();
    expect(screen.getByRole('alert')).toHaveTextContent('No pudimos cargar las reseñas.');
    expect(screen.queryByText('Sin reseñas todavía')).not.toBeInTheDocument();
  });

  it('admin (non-owner) sees the admin actions menu and can pause the product after confirming', async () => {
    mockProduct();
    mockAvailability();
    mockReviews([]);
    mockFavorites([]);
    mockQuoteStatic(0, 0, 0);
    loginAs(ADMIN_ID, ['ROLE_ADMIN']);

    let patchBody: Record<string, unknown> | null = null;
    server.use(
      http.patch('*/api/products/:id', async ({ request }) => {
        patchBody = (await request.json()) as Record<string, unknown>;
        return HttpResponse.json(makeProduct({ status: 'PAUSED' }), { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText(PRODUCT_TITLE);

    fireEvent.click(screen.getByRole('button', { name: 'Acciones de administrador' }));
    fireEvent.click(screen.getByRole('button', { name: 'Pausar' }));

    await screen.findByText('¿Pausar publicación?');
    fireEvent.click(screen.getByRole('button', { name: 'Sí, pausar' }));

    await waitFor(() => expect(patchBody).toEqual({ status: 'PAUSED' }));
  });
});
