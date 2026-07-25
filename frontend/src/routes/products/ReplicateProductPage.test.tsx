// `ReplicateProductPage` gates itself on `GET /products/:id` (source) + `GET /locations`
// before rendering the form — same "await the guard" discipline as
// `routes/onboarding/PickupSpotOnboardingPage.test.tsx` / `routes/profile/ProfilePage.test.tsx`.
// The MSW server starts EMPTY (`test/setup.ts`) — every test defines its own handlers for
// every endpoint this screen touches (`GET /products/:id`, `GET /locations`,
// `GET /users/:id/pickup-spots`, `POST /products`).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useParams } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { AuthProvider } from '../../auth/AuthContext';
import * as tokenStore from '../../auth/tokenStore';
import { setLanguage } from '../../i18n';
import { ReplicateProductPage } from './ReplicateProductPage';
import type { LocationOption, SourceProduct } from '../../api/queries/replicate';
import type { PickupSpot } from '../../api/queries/pickupSpots';

const SOURCE_ID = 101;
const PROVIDER_ID = 2;
const RENTER_ID = 1;

const SOURCE_TITLE = 'Campera de esquí premium';
const TITLE_LABEL = 'Título del producto *';
const DESCRIPTION_LABEL = 'Descripción *';
const PRICE_LABEL = 'Precio por defecto *';
const CURRENCY_LABEL = 'Moneda *';
const DISCARD_LABEL = 'Cancelar';
const SUBMIT_LABEL = 'Crear publicación';

function makeSourceProduct(overrides: Partial<SourceProduct> = {}): SourceProduct {
  return {
    id: SOURCE_ID,
    title: SOURCE_TITLE,
    description: 'Campera impermeable y térmica, ideal para pistas exigentes.',
    location: 'BARILOCHE',
    condition: 'LIKE_NEW',
    size: 'M',
    brand: 'Rossignol',
    gender: 'UNISEX',
    category: 'JACKET',
    paymentPreference: 'BOTH',
    providerId: PROVIDER_ID,
    defaultPrice: { amount: 25, currency: 'USD' },
    imageIds: [9101, 9102],
    pickupSpots: [
      { id: 1, description: 'Local en el centro de Bariloche', availabilityFrom: '09:00:00', availabilityTo: '18:00:00' },
    ],
    _links: { self: { href: `/api/products/${SOURCE_ID}` } },
    ...overrides,
  };
}

const LOCATIONS: LocationOption[] = [
  { id: 1, city: 'Bariloche', region: 'Río Negro', slug: 'bariloche', status: 'ACTIVE' },
  { id: 2, city: 'Ushuaia', region: 'Tierra del Fuego', slug: 'ushuaia', status: 'ACTIVE' },
];

const PICKUP_SPOTS: PickupSpot[] = [
  {
    id: 1,
    userId: PROVIDER_ID,
    description: 'Local en el centro de Bariloche',
    availabilityFrom: '09:00:00',
    availabilityTo: '18:00:00',
    _links: { self: { href: `/api/users/${PROVIDER_ID}/pickup-spots/1` } },
  },
  {
    id: 2,
    userId: PROVIDER_ID,
    description: 'Depósito en Km 5, San Carlos de Bariloche',
    availabilityFrom: null,
    availabilityTo: null,
    _links: { self: { href: `/api/users/${PROVIDER_ID}/pickup-spots/2` } },
  },
];

function mockProduct(overrides: Partial<SourceProduct> = {}): void {
  server.use(
    http.get('*/api/products/:id', () => HttpResponse.json(makeSourceProduct(overrides), { status: 200 })),
  );
}

function mockLocations(): void {
  server.use(http.get('*/api/locations', () => HttpResponse.json(LOCATIONS, { status: 200 })));
}

function mockPickupSpots(): void {
  server.use(http.get('*/api/users/:id/pickup-spots', () => HttpResponse.json(PICKUP_SPOTS, { status: 200 })));
}

/** JWT de prueba con el claim `uid` que `getCurrentUserId()` decodifica — mismo patrón que `auth/ProtectedRoute.test.tsx`. */
function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function loginAs(userId: number): void {
  tokenStore.setAccess(makeToken({ sub: `user-${userId}@example.com`, uid: userId, roles: ['ROLE_USER'] }));
}

/** Placeholder for `/products/:id` — both "discard" and a successful create land here. */
function ProductPagePlaceholder() {
  const { id } = useParams<{ id: string }>();
  return <div data-testid="product-page">{id}</div>;
}

function renderPage(initialPath = `/products/${SOURCE_ID}/replicate`) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <Routes>
            <Route path="/products/:id/replicate" element={<ReplicateProductPage />} />
            <Route path="/products/:id" element={<ProductPagePlaceholder />} />
          </Routes>
        </MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  // Sin esto, el idioma inicial depende de `navigator.language` (jsdom = "en-US").
  setLanguage('es');
  loginAs(PROVIDER_ID);
});

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('ReplicateProductPage', () => {
  it('prefills the form from the source product, and currency is editable (unlike /edit)', async () => {
    mockProduct();
    mockLocations();
    mockPickupSpots();

    renderPage();

    expect(await screen.findByLabelText(TITLE_LABEL)).toHaveValue(SOURCE_TITLE);
    expect(screen.getByLabelText(DESCRIPTION_LABEL)).toHaveValue(
      'Campera impermeable y térmica, ideal para pistas exigentes.',
    );
    expect(screen.getByLabelText(PRICE_LABEL)).toHaveValue(25);

    const currencySelect = screen.getByLabelText(CURRENCY_LABEL) as HTMLSelectElement;
    expect(currencySelect).toHaveValue('USD');
    expect(currencySelect).not.toBeDisabled();
    expect(currencySelect.tagName).toBe('SELECT');
  });

  it('"Cancelar" always links to the SOURCE product, never a route depending on the new one', async () => {
    mockProduct();
    mockLocations();
    mockPickupSpots();

    renderPage();

    await screen.findByLabelText(TITLE_LABEL);
    const discardLink = screen.getByRole('link', { name: DISCARD_LABEL });
    expect(discardLink).toHaveAttribute('href', `/products/${SOURCE_ID}`);

    fireEvent.click(discardLink);

    const destination = await screen.findByTestId('product-page');
    expect(destination).toHaveTextContent(String(SOURCE_ID));
  });

  it('submits source + retained imageIds, and navigates to /products/{newId} from the Location header', async () => {
    mockProduct();
    mockLocations();
    mockPickupSpots();

    let capturedForm: FormData | null = null;
    server.use(
      http.post('*/api/products', async ({ request }) => {
        capturedForm = await request.formData();
        return new HttpResponse(null, { status: 201, headers: { Location: '/api/products/999' } });
      }),
    );

    renderPage();

    await screen.findByLabelText(TITLE_LABEL);
    fireEvent.click(screen.getByRole('button', { name: SUBMIT_LABEL }));

    const destination = await screen.findByTestId('product-page');
    expect(destination).toHaveTextContent('999');

    expect(capturedForm).not.toBeNull();
    const form = capturedForm as unknown as FormData;
    expect(form.get('source')).toBe(String(SOURCE_ID));
    expect(form.getAll('imageIds')).toEqual(['9101', '9102']);
    expect(form.get('title')).toBe(SOURCE_TITLE);
    expect(form.get('currency')).toBe('USD');
    expect(form.get('locationId')).toBe('1');
  });

  it('shows the 403 error page when the logged-in user is not the source product owner', async () => {
    loginAs(RENTER_ID);
    mockProduct();
    mockLocations();
    mockPickupSpots();

    renderPage();

    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '403');
    expect(screen.queryByLabelText(TITLE_LABEL)).not.toBeInTheDocument();
  });

  it('shows the 404 error page for a non-numeric :id, without ever calling the API', async () => {
    let called = false;
    server.use(
      http.get('*/api/products/:id', () => {
        called = true;
        return HttpResponse.json(makeSourceProduct(), { status: 200 });
      }),
    );
    mockLocations();

    renderPage('/products/not-a-number/replicate');

    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '404');
    expect(called).toBe(false);
  });
});
