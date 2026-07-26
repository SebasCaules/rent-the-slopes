// `PickupSpotOnboardingPage` gates itself on `GET /users/{id}` (`useSelfUser`) before
// rendering the wall — mirrors `PickupSpotSetupController.setup`/`.submit`, which both
// redirect to `/` up front when `!onboardingPolicy.requiresOnboarding(loggedUser)`.
// Interactions with the form must therefore `await` the guard to resolve first
// (`findBy*`, not the synchronous `getBy*`). Every test defines its own
// `GET /users/:id` handler for full control over the exact `SelfUser` shape — same
// pattern as `routes/profile/ProfilePage.test.tsx` (the MSW server starts EMPTY per
// `test/setup.ts`, there is no default handler to fall back on). It also uses
// `useMutation` (TanStack Query, via `api/queries/pickupSpots.ts`) and `useAuth()`
// (logout) — the test mounts with `MemoryRouter` + `QueryClientProvider` +
// `AuthProvider` propios, combinando el patrón de `routes/LoginPage.test.tsx`
// (auth+router) y `components/ErrorPage.integration.test.tsx` (query client fresco
// por test).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { AuthProvider } from '../../auth/AuthContext';
import * as tokenStore from '../../auth/tokenStore';
import { setLanguage } from '../../i18n';
import { PickupSpotOnboardingPage } from './PickupSpotOnboardingPage';
import type { MissingProfileField, SelfUser } from '../../api/queries/users';

const USER_ID = 1;
const SUBMIT_LABEL = 'Guardar y continuar';
const DESCRIPTION_LABEL = 'Dirección';

function makeSelfUser(overrides: Partial<SelfUser> = {}): SelfUser {
  return {
    id: USER_ID,
    name: 'Julieta',
    surname: 'Fernández',
    email: 'renter@example.com',
    cbu: null,
    profilePictureImageId: null,
    missingPublishPrerequisites: ['PICKUP_SPOTS'],
    hasActiveRents: false,
    bankTransferObligation: false,
    missingProfileFields: [],
    _links: { self: { href: `/api/users/${USER_ID}` } },
    ...overrides,
  };
}

function mockSelfUser(overrides: Partial<SelfUser> = {}): void {
  server.use(
    http.get('*/api/users/:id', () => HttpResponse.json(makeSelfUser(overrides), { status: 200 })),
  );
}

/** JWT de prueba con el claim `uid` que `getCurrentUserId()` (`api/queries/users.ts`) decodifica — mismo patrón que `auth/ProtectedRoute.test.tsx`. */
function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function loginAs(userId: number): void {
  tokenStore.setAccess(makeToken({ sub: 'renter@example.com', uid: userId, roles: ['ROLE_USER'] }));
}

/**
 * Revela un valor en el drum de horas del wheel `wheelIndex` (0 = "from", 1 = "to")
 * — cada `TimeWheel` renderiza 3 `.profile-tw-drum` (hora, minuto, período) en ese
 * orden, así que el wheel N empieza en el índice `N * 3` (mismo patrón que
 * `components/TimeWheel.test.tsx`, extendido a más de un wheel por contenedor).
 */
function clickHourUp(container: HTMLElement, wheelIndex: number): void {
  const drums = container.querySelectorAll('.profile-tw-drum');
  const hourDrum = drums[wheelIndex * 3];
  const upButton = hourDrum?.querySelector<HTMLButtonElement>('.profile-tw-drum__btn--up');
  if (!upButton) {
    throw new Error(`hour "up" button not found for wheel ${wheelIndex}`);
  }
  fireEvent.click(upButton);
}

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <MemoryRouter initialEntries={['/onboarding/pickup-spot']}>
          <Routes>
            <Route path="/onboarding/pickup-spot" element={<PickupSpotOnboardingPage />} />
            <Route path="/" element={<div data-testid="home-page">home</div>} />
            <Route path="/login" element={<div data-testid="login-page">login</div>} />
          </Routes>
        </MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  // Sin esto, el idioma inicial depende de `navigator.language` (jsdom = "en-US") —
  // mismo motivo que `routes/useDocumentTitle.test.ts`.
  setLanguage('es');
  loginAs(USER_ID);
});

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('PickupSpotOnboardingPage', () => {
  it('creates the first pickup spot and always redirects to / on success (no query params)', async () => {
    mockSelfUser();
    let capturedUrl = '';
    let capturedBody: unknown;
    server.use(
      http.post('*/api/users/:id/pickup-spots', async ({ request, params }) => {
        expect(params.id).toBe(String(USER_ID));
        capturedUrl = request.url;
        capturedBody = await request.json();
        return new HttpResponse(null, {
          status: 201,
          headers: { Location: `/api/users/${USER_ID}/pickup-spots/9` },
        });
      }),
    );

    const { container } = renderPage();

    await screen.findByLabelText(DESCRIPTION_LABEL);
    fireEvent.change(screen.getByLabelText(DESCRIPTION_LABEL), {
      target: { value: 'Lobby del Hotel Catedral, Bariloche' },
    });
    clickHourUp(container, 0); // from -> 09:00 (unconstrained seed)
    clickHourUp(container, 1); // to -> 10:00 (min=09:00 ya en el wheel "from")

    fireEvent.click(screen.getByRole('button', { name: SUBMIT_LABEL }));

    const destination = await screen.findByTestId('home-page');
    expect(destination).toBeInTheDocument();

    expect(capturedUrl).toContain(`/api/users/${USER_ID}/pickup-spots`);
    expect(capturedBody).toEqual({
      description: 'Lobby del Hotel Catedral, Bariloche',
      availabilityFrom: '09:00:00',
      availabilityTo: '10:00:00',
    });
  });

  it('shows the backend conflict message on a 409 duplicate-description response and does not navigate away', async () => {
    mockSelfUser();
    const CONFLICT_MESSAGE = 'Ya existe un punto de retiro activo con esa descripción.';
    server.use(
      http.post('*/api/users/:id/pickup-spots', () =>
        HttpResponse.json([{ errorMessage: CONFLICT_MESSAGE }], { status: 409 }),
      ),
    );

    const { container } = renderPage();

    await screen.findByLabelText(DESCRIPTION_LABEL);
    fireEvent.change(screen.getByLabelText(DESCRIPTION_LABEL), {
      target: { value: 'Local en el centro de Bariloche' },
    });
    clickHourUp(container, 0);
    clickHourUp(container, 1);
    fireEvent.click(screen.getByRole('button', { name: SUBMIT_LABEL }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(CONFLICT_MESSAGE);
    expect(screen.queryByTestId('home-page')).not.toBeInTheDocument();
    // El form sigue montado con lo ya tipeado — se puede reintentar con otra descripción.
    expect(screen.getByLabelText(DESCRIPTION_LABEL)).toHaveValue('Local en el centro de Bariloche');
  });

  it('blocks submit with a visible error when the description is empty, without calling the API', async () => {
    mockSelfUser();
    let called = false;
    server.use(
      http.post('*/api/users/:id/pickup-spots', () => {
        called = true;
        return new HttpResponse(null, { status: 201 });
      }),
    );

    const { container } = renderPage();

    await screen.findByLabelText(DESCRIPTION_LABEL);
    // Horario completo, descripción vacía — el único bloqueo debe ser la descripción.
    clickHourUp(container, 0);
    clickHourUp(container, 1);
    fireEvent.click(screen.getByRole('button', { name: SUBMIT_LABEL }));

    expect(screen.getByText('Este campo es obligatorio.')).toBeInTheDocument();
    expect(called).toBe(false);
  });

  it('renders the missing-fields chips when GET /users/{id} reports incomplete legacy profile fields', async () => {
    const missingProfileFields: MissingProfileField[] = ['ADDRESS', 'AVAILABILITY_FROM', 'AVAILABILITY_TO'];
    mockSelfUser({ missingProfileFields });

    renderPage();

    // Wait for the form (only present once the guard query has resolved) before
    // querying the banner — `PageLoading`'s placeholder is also `role="status"`
    // while the query is in flight, so `findByRole('status')` right after render
    // would race and match the loading placeholder instead of the banner.
    await screen.findByLabelText(DESCRIPTION_LABEL);
    const banner = screen.getByRole('status');
    expect(banner).toHaveTextContent('Te falta completar:');
    expect(within(banner).getByText('Dirección')).toBeInTheDocument();
    expect(within(banner).getByText('Horario desde')).toBeInTheDocument();
    expect(within(banner).getByText('Horario hasta')).toBeInTheDocument();
  });

  it('renders no missing-fields banner when GET /users/{id} reports no missing legacy profile fields', async () => {
    mockSelfUser({ missingProfileFields: [] });

    renderPage();

    await screen.findByLabelText(DESCRIPTION_LABEL);
    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });

  it('redirects to / without rendering the wall when the user no longer requires onboarding', async () => {
    mockSelfUser({ missingPublishPrerequisites: [] });

    renderPage();

    expect(await screen.findByTestId('home-page')).toBeInTheDocument();
    expect(screen.queryByLabelText(DESCRIPTION_LABEL)).not.toBeInTheDocument();
  });
});
