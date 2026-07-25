// EditProductPage.test.tsx — S-F1.7 done-test (`05 §S-F1.7`).
//
// Each test defines its own `GET /products/:id` / `GET /locations` /
// `GET /users/:id/pickup-spots` / `PATCH /products/:id` handlers via `server.use(...)`
// (same pattern as `routes/profile/ProfilePage.test.tsx`) instead of relying on the shared
// mutable db in `test/msw/handlers.ts` — full control over the exact `ProductDetailDto`
// per scenario (conflicting special price, image count, etc).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { setLanguage } from '../../i18n';
import { EditProductPage } from './EditProductPage';
import * as tokenStore from '../../auth/tokenStore';

const PRODUCT_ID = 101;
const PROVIDER_ID = 2;

interface SpecialPriceFixture {
  from: string;
  to: string;
  amount: number;
}

interface ProductFixture {
  id: number;
  title: string;
  description: string;
  location: string;
  condition: string;
  size: string | null;
  brand: string;
  gender: string;
  category: string;
  paymentPreference: string;
  status: string;
  createdAt: string;
  providerId: number;
  defaultPrice: { id: number; priceFrom: string; priceTo: string | null; amount: number; currency: string };
  effectivePrice: { id: number; priceFrom: string; priceTo: string | null; amount: number; currency: string };
  rating: number;
  ratingCount: number;
  imageIds: number[];
  pickupSpots: Array<{
    id: number;
    userId: number;
    description: string;
    availabilityFrom: string | null;
    availabilityTo: string | null;
    _links: { self: { href: string } };
  }>;
  specialPrices: SpecialPriceFixture[];
  _links: Record<string, { href: string }>;
}

function makeProduct(overrides: Partial<ProductFixture> = {}): ProductFixture {
  return {
    id: PRODUCT_ID,
    title: 'Campera de esquí premium',
    description: 'Campera impermeable y térmica, ideal para pistas exigentes.',
    location: 'BARILOCHE',
    condition: 'LIKE_NEW',
    size: 'M',
    brand: 'Rossignol',
    gender: 'UNISEX',
    category: 'CLOTHING',
    paymentPreference: 'BOTH',
    status: 'ACTIVE',
    createdAt: '2026-05-10T14:30:00',
    providerId: PROVIDER_ID,
    defaultPrice: { id: 9101, priceFrom: '2020-01-01', priceTo: null, amount: 25, currency: 'USD' },
    effectivePrice: { id: 9101, priceFrom: '2020-01-01', priceTo: null, amount: 25, currency: 'USD' },
    rating: 4.5,
    ratingCount: 12,
    imageIds: [9101, 9102],
    pickupSpots: [
      {
        id: 1,
        userId: PROVIDER_ID,
        description: 'Local en el centro de Bariloche',
        availabilityFrom: '09:00:00',
        availabilityTo: '18:00:00',
        _links: { self: { href: `/api/users/${PROVIDER_ID}/pickup-spots/1` } },
      },
    ],
    specialPrices: [],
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

const LOCATIONS = [{ id: 1, city: 'Bariloche', region: 'Río Negro', slug: 'bariloche' }];

function mockProduct(product: ProductFixture): void {
  server.use(http.get('*/api/products/:id', () => HttpResponse.json(product, { status: 200 })));
}

function mockLocations(locations = LOCATIONS): void {
  server.use(
    http.get('*/api/locations', () =>
      HttpResponse.json(locations, { status: 200, headers: { Link: '', 'X-Total-Count': String(locations.length) } }),
    ),
  );
}

function mockPickupSpots(): void {
  server.use(
    http.get('*/api/users/:id/pickup-spots', () =>
      HttpResponse.json(makeProduct().pickupSpots, { status: 200, headers: { Link: '', 'X-Total-Count': '1' } }),
    ),
  );
}

/** JWT de prueba (`header.payload.signature`, sin firma real — igual patrón que `ProfilePage.test.tsx`). */
function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function loginAsOwner(): void {
  tokenStore.setAccess(makeToken({ sub: 'provider@example.com', uid: PROVIDER_ID, roles: ['ROLE_USER'] }));
}

function renderEditPage(initialPath = `/products/${PRODUCT_ID}/edit`) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route path="/products/:id/edit" element={<EditProductPage />} />
          <Route path="/my-listings" element={<div data-testid="my-listings-page">my listings</div>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  setLanguage('es');
  loginAsOwner();
  mockLocations();
  mockPickupSpots();
});

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('EditProductPage', () => {
  it('reordering the existing image gallery sends the reordered ids as imageIds in the PATCH', async () => {
    mockProduct(makeProduct());
    let patchBody: unknown = null;
    server.use(
      http.patch('*/api/products/:id', async ({ request }) => {
        patchBody = await request.json();
        return HttpResponse.json(makeProduct(), { status: 200 });
      }),
    );

    const { container } = renderEditPage();
    await screen.findByDisplayValue('Campera de esquí premium');

    const cards = container.querySelectorAll('.image-preview-card');
    expect(cards).toHaveLength(2);

    // Drag card 0 onto card 1 -> [9102, 9101].
    fireEvent.dragStart(cards[0], { dataTransfer: {} });
    fireEvent.dragOver(cards[1], { dataTransfer: {} });
    fireEvent.drop(cards[1], { dataTransfer: {} });

    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }));

    await waitFor(() => expect(patchBody).not.toBeNull());
    expect(patchBody).toMatchObject({ imageIds: [9102, 9101] });
  });

  it('blocks the submit with a conflict modal when a special price matches the default amount, and only saves after confirming', async () => {
    mockProduct(makeProduct({ specialPrices: [{ from: '2026-08-01', to: '2026-08-10', amount: 25 }] }));
    let patchCalls = 0;
    let patchBody: unknown = null;
    server.use(
      http.patch('*/api/products/:id', async ({ request }) => {
        patchCalls += 1;
        patchBody = await request.json();
        return HttpResponse.json(makeProduct({ specialPrices: [] }), { status: 200 });
      }),
    );

    renderEditPage();
    await screen.findByDisplayValue('Campera de esquí premium');

    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }));

    expect(await screen.findByText('Precio especial conflictivo')).toBeInTheDocument();
    expect(patchCalls).toBe(0);

    fireEvent.click(screen.getByRole('button', { name: 'Eliminar conflictivos y guardar' }));

    await waitFor(() => expect(patchCalls).toBe(1));
    expect(patchBody).toMatchObject({ specialPrices: [] });
  });

  it('does not render an editable currency control, but preserves the original currency in the PATCH payload', async () => {
    mockProduct(makeProduct());
    let patchBody: unknown = null;
    server.use(
      http.patch('*/api/products/:id', async ({ request }) => {
        patchBody = await request.json();
        return HttpResponse.json(makeProduct(), { status: 200 });
      }),
    );

    renderEditPage();
    await screen.findByDisplayValue('Campera de esquí premium');

    expect(screen.queryByLabelText('Moneda *')).not.toBeInTheDocument();
    expect(screen.getByText('USD $')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }));

    await waitFor(() => expect(patchBody).not.toBeNull());
    expect(patchBody).toMatchObject({ currency: 'USD' });
  });

  it('blocks submit with the @AtLeastOneImage message when every existing image is removed and none are added', async () => {
    mockProduct(makeProduct());
    let patchCalls = 0;
    server.use(
      http.patch('*/api/products/:id', () => {
        patchCalls += 1;
        return HttpResponse.json(makeProduct(), { status: 200 });
      }),
    );

    const { container } = renderEditPage();
    await screen.findByDisplayValue('Campera de esquí premium');

    fireEvent.click(container.querySelectorAll('.image-preview-card__delete')[0]);
    fireEvent.click(container.querySelectorAll('.image-preview-card__delete')[0]);
    expect(container.querySelectorAll('.image-preview-card')).toHaveLength(0);

    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }));

    expect(await screen.findByText('Tenés que conservar o subir al menos una imagen.')).toBeInTheDocument();
    expect(patchCalls).toBe(0);
  });

  it('does NOT trigger @AtLeastOneImage when existing images remain, even with zero newly-added files', async () => {
    mockProduct(makeProduct());
    let patchCalls = 0;
    server.use(
      http.patch('*/api/products/:id', () => {
        patchCalls += 1;
        return HttpResponse.json(makeProduct(), { status: 200 });
      }),
    );

    renderEditPage();
    await screen.findByDisplayValue('Campera de esquí premium');

    fireEvent.click(screen.getByRole('button', { name: 'Guardar cambios' }));

    await waitFor(() => expect(patchCalls).toBe(1));
    expect(screen.queryByText('Tenés que conservar o subir al menos una imagen.')).not.toBeInTheDocument();
  });

  it('"Descartar" navigates to /my-listings (not history.back())', async () => {
    mockProduct(makeProduct());
    renderEditPage();
    await screen.findByDisplayValue('Campera de esquí premium');

    fireEvent.click(screen.getByRole('link', { name: 'Descartar' }));

    expect(await screen.findByTestId('my-listings-page')).toBeInTheDocument();
  });
});
