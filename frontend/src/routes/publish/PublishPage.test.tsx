// `PublishPage` necesita `<QueryClientProvider>` (TanStack Query) y `<MemoryRouter>`
// (gate `<Navigate>`, `useNavigate` post-submit) — mismo patrón que
// `routes/profile/ProfilePage.test.tsx`. Cada test define sus propios handlers vía
// `server.use(...)` para controlar el `SelfUser`/catálogo de pickup spots/locations
// exacto del escenario.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { setLanguage } from '../../i18n';
import { PublishPage } from './PublishPage';
import * as tokenStore from '../../auth/tokenStore';

setLanguage('es');

const USER_ID = 5;

interface SelfUserFixture {
  id: number;
  name: string;
  surname: string;
  email: string;
  cbu: string | null;
  profilePictureImageId: number | null;
  missingPublishPrerequisites: string[];
  hasActiveRents: boolean;
  bankTransferObligation: boolean;
  missingProfileFields: string[];
  _links: Record<string, { href: string }>;
}

function makeSelfUser(overrides: Partial<SelfUserFixture> = {}): SelfUserFixture {
  return {
    id: USER_ID,
    name: 'Ana',
    surname: 'Gómez',
    email: 'provider@example.com',
    cbu: '0000003100000000000001',
    profilePictureImageId: null,
    missingPublishPrerequisites: [],
    hasActiveRents: false,
    bankTransferObligation: false,
    missingProfileFields: [],
    _links: { self: { href: `/api/users/${USER_ID}` } },
    ...overrides,
  };
}

/** JWT de prueba (`header.payload.signature`, sin firma real — igual patrón que `ProtectedRoute.test.tsx`). */
function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function loginAsSelf(): void {
  tokenStore.setAccess(makeToken({ sub: 'provider@example.com', uid: USER_ID, roles: ['ROLE_USER'] }));
}

function mockSelfUser(overrides: Partial<SelfUserFixture> = {}): SelfUserFixture {
  const user = makeSelfUser(overrides);
  server.use(http.get('*/api/users/:id', () => HttpResponse.json(user, { status: 200 })));
  return user;
}

const CATALOG_SPOT = {
  id: 1,
  userId: USER_ID,
  description: 'Local en el centro de Bariloche',
  availabilityFrom: '09:00:00',
  availabilityTo: '18:00:00',
  _links: { self: { href: `/api/users/${USER_ID}/pickup-spots/1` } },
};

function mockPickupSpots(spots: unknown[] = [CATALOG_SPOT]): void {
  server.use(http.get('*/api/users/:id/pickup-spots', () => HttpResponse.json(spots, { status: 200 })));
}

function mockLocations(locations: unknown[] = [{ id: 1, city: 'Bariloche', region: 'Río Negro', slug: 'bariloche' }]): void {
  server.use(http.get('*/api/locations', () => HttpResponse.json(locations, { status: 200 })));
}

/** Renders `location.pathname + location.search` so a test can assert the exact URL navigated to (no hidden query string). */
function OnboardingWallProbe() {
  const location = useLocation();
  return <div data-testid="onboarding-wall">{location.pathname + location.search}</div>;
}

function renderPublishPage(initialPath = '/publish') {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route path="/publish" element={<PublishPage />} />
          <Route path="/login" element={<div data-testid="login-page" />} />
          <Route path="/onboarding/pickup-spot" element={<OnboardingWallProbe />} />
          <Route path="/products/:id" element={<div data-testid="product-detail" />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

/** Completa todos los campos obligatorios del happy path (sin precios especiales ni spots nuevos). */
function fillRequiredFields(): void {
  fireEvent.change(screen.getByLabelText('Título del producto *'), { target: { value: 'Skis Rossignol' } });
  fireEvent.change(screen.getByLabelText('Descripción *'), {
    target: { value: 'Skis en buen estado, ideales para principiantes.' },
  });
  fireEvent.change(screen.getByLabelText('Ubicación *'), { target: { value: '1' } });
  fireEvent.change(screen.getByLabelText('Categoría *'), { target: { value: 'SKIS' } });
  fireEvent.change(screen.getByLabelText('Género *'), { target: { value: 'UNISEX' } });
  fireEvent.change(screen.getByLabelText('Condición *'), { target: { value: 'GOOD' } });
  fireEvent.change(screen.getByLabelText('Precio por defecto *'), { target: { value: '45' } });
  fireEvent.change(screen.getByLabelText('Moneda *'), { target: { value: 'USD' } });

  fireEvent.click(screen.getByRole('checkbox', { name: /Efectivo/i }));
  fireEvent.click(screen.getByRole('checkbox', { name: new RegExp(CATALOG_SPOT.description) }));

  const fileInput = document.getElementById('product-images') as HTMLInputElement;
  const file = new File(['binary'], 'ski.jpg', { type: 'image/jpeg' });
  fireEvent.change(fileInput, { target: { files: [file] } });
}

beforeEach(() => {
  // jsdom no implementa createObjectURL/revokeObjectURL — mismo stub que
  // `hooks/useProductImageEditor.test.ts`.
  (URL as unknown as { createObjectURL: (f: File) => string }).createObjectURL = vi.fn(
    () => `blob:mock-${Math.random()}`,
  );
  (URL as unknown as { revokeObjectURL: (u: string) => void }).revokeObjectURL = vi.fn();
});

afterEach(() => {
  cleanup();
  tokenStore.clear();
});

describe('PublishPage', () => {
  it('redirects to the onboarding wall (no ?next= — that screen ignores query params) when the user has no pickup spots yet', async () => {
    loginAsSelf();
    mockSelfUser({ missingPublishPrerequisites: ['PICKUP_SPOTS'] });
    mockPickupSpots([]);
    mockLocations();

    renderPublishPage();

    await waitFor(() => expect(screen.getByTestId('onboarding-wall')).toBeInTheDocument());
    // Exacto (sin `?next=...`): esa pantalla (S-F0.7) declara que no lee query params.
    expect(screen.getByTestId('onboarding-wall').textContent).toBe('/onboarding/pickup-spot');
    expect(screen.queryByLabelText('Título del producto *')).not.toBeInTheDocument();
  });

  it('blocks enabling bank transfer without a CBU and shows the profile link', async () => {
    loginAsSelf();
    mockSelfUser({ cbu: null });
    mockPickupSpots();
    mockLocations();

    renderPublishPage();

    await screen.findByLabelText('Título del producto *');

    const transferCheckbox = screen.getByRole('checkbox', { name: /Transferencia bancaria/i }) as HTMLInputElement;
    fireEvent.click(transferCheckbox);

    expect(transferCheckbox.checked).toBe(false);
    expect(screen.getByText('Necesitás cargar un CBU en tu perfil para aceptar transferencias.')).toBeInTheDocument();
    expect(screen.getByText('tu perfil').closest('a')).toHaveAttribute('href', '/profile');
  });

  it('requires at least one payment method before allowing submit', async () => {
    loginAsSelf();
    mockSelfUser();
    mockPickupSpots();
    mockLocations();

    let requestReceived = false;
    server.use(
      http.post('*/api/products', () => {
        requestReceived = true;
        return HttpResponse.json(null, { status: 201 });
      }),
    );

    renderPublishPage();

    await screen.findByLabelText('Título del producto *');

    // Completa todo menos el método de pago.
    fireEvent.change(screen.getByLabelText('Título del producto *'), { target: { value: 'Skis Rossignol' } });
    fireEvent.change(screen.getByLabelText('Descripción *'), { target: { value: 'Descripción de prueba suficientemente larga.' } });
    fireEvent.change(screen.getByLabelText('Ubicación *'), { target: { value: '1' } });
    fireEvent.change(screen.getByLabelText('Categoría *'), { target: { value: 'SKIS' } });
    fireEvent.change(screen.getByLabelText('Género *'), { target: { value: 'UNISEX' } });
    fireEvent.change(screen.getByLabelText('Condición *'), { target: { value: 'GOOD' } });
    fireEvent.change(screen.getByLabelText('Precio por defecto *'), { target: { value: '45' } });
    fireEvent.change(screen.getByLabelText('Moneda *'), { target: { value: 'USD' } });
    fireEvent.click(screen.getByRole('checkbox', { name: new RegExp(CATALOG_SPOT.description) }));
    const fileInput = document.getElementById('product-images') as HTMLInputElement;
    fireEvent.change(fileInput, { target: { files: [new File(['binary'], 'ski.jpg', { type: 'image/jpeg' })] } });

    fireEvent.click(screen.getByText('Publicar producto'));

    await waitFor(() => expect(screen.getByText('Elegí al menos un método de pago.')).toBeInTheDocument());
    expect(requestReceived).toBe(false);
  });

  it('submits the multipart payload and navigates to the new product on success', async () => {
    // La captura del `request.formData()` real (con el `File`) se prueba aparte, sin red,
    // en `api/queries/publish.test.ts#buildFormData` — leer un body multipart con un
    // `File` de jsdom a través del interceptor de MSW en este entorno (jsdom + Node) se
    // cuelga indefinidamente (limitación conocida de esa combinación, no de este código).
    // Acá el handler NO lee el body: solo verifica que la request llegó (método + URL +
    // `Content-Type` multipart) y que el flujo de éxito (extracción del id del header +
    // navegación) funciona.
    loginAsSelf();
    mockSelfUser();
    mockPickupSpots();
    mockLocations();

    let requestMethod: string | undefined;
    let requestUrl: string | undefined;
    let requestContentType: string | null | undefined;
    server.use(
      http.post('*/api/products', ({ request }) => {
        requestMethod = request.method;
        requestUrl = request.url;
        requestContentType = request.headers.get('content-type');
        return HttpResponse.json(null, {
          status: 201,
          headers: { Location: '/api/products/42', 'X-Rent-Slopes-Resource-Id': '42' },
        });
      }),
    );

    renderPublishPage();

    await screen.findByLabelText('Título del producto *');
    fillRequiredFields();

    fireEvent.click(screen.getByText('Publicar producto'));

    await waitFor(() => expect(screen.getByTestId('product-detail')).toBeInTheDocument());

    expect(requestMethod).toBe('POST');
    expect(requestUrl).toContain('/api/products');
    expect(requestContentType).toMatch(/^multipart\/form-data/);
  });

  it('maps a 400 field error on a special price row to that row, not a generic banner', async () => {
    loginAsSelf();
    mockSelfUser();
    mockPickupSpots();
    mockLocations();

    server.use(
      http.post('*/api/products', () =>
        HttpResponse.json(
          [{ field: 'specialPrices[0].priceTo', errorMessage: 'La fecha de fin debe ser posterior a la de inicio.' }],
          { status: 400 },
        ),
      ),
    );

    renderPublishPage();

    await screen.findByLabelText('Título del producto *');
    fillRequiredFields();

    fireEvent.click(screen.getByText('+ Agregar precio especial'));
    fireEvent.change(document.getElementById('sp-from-0') as HTMLInputElement, { target: { value: '2026-08-01' } });
    fireEvent.change(document.getElementById('sp-to-0') as HTMLInputElement, { target: { value: '2026-08-05' } });
    fireEvent.change(document.getElementById('sp-amount-0') as HTMLInputElement, { target: { value: '60' } });

    fireEvent.click(screen.getByText('Publicar producto'));

    await waitFor(() =>
      expect(screen.getByText('La fecha de fin debe ser posterior a la de inicio.')).toBeInTheDocument(),
    );
  });
});
