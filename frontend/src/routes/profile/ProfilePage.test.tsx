// `ProfilePage` necesita `<QueryClientProvider>` (TanStack Query),
// `<AuthProvider>` (logout tras dar de baja la cuenta) y `<MemoryRouter>`
// (`useSearchParams` para `?intent=publish`, `useNavigate` post-deactivate) —
// mismo patrón que `routes/auth/RegisterPage.test.tsx`. Cada test define sus
// propios handlers vía `server.use(...)` para tener control total sobre el
// `SelfUser`/`PickupSpot[]` exacto del escenario (en vez del db mutable
// compartido de `test/msw/handlers.ts`).
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { setLanguage } from '../../i18n';
import { ProfilePage } from './ProfilePage';
import { AuthProvider } from '../../auth/AuthContext';
import { ToastProvider } from '../../components/ToastProvider';
import * as tokenStore from '../../auth/tokenStore';

const USER_ID = 2;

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
    name: 'Martín',
    surname: 'Olmedo',
    email: 'provider@example.com',
    cbu: '0000003100000000000001',
    profilePictureImageId: null,
    missingPublishPrerequisites: [],
    hasActiveRents: false,
    bankTransferObligation: false,
    missingProfileFields: [],
    _links: {
      self: { href: `/api/users/${USER_ID}` },
      pickupSpots: { href: `/api/users/${USER_ID}/pickup-spots` },
    },
    ...overrides,
  };
}

interface PickupSpotFixture {
  id: number;
  userId: number;
  description: string;
  availabilityFrom: string | null;
  availabilityTo: string | null;
  _links: { self: { href: string } };
}

function makeSpot(overrides: Partial<PickupSpotFixture> = {}): PickupSpotFixture {
  return {
    id: 1,
    userId: USER_ID,
    description: 'Local en el centro de Bariloche',
    availabilityFrom: '09:00:00',
    availabilityTo: '18:00:00',
    _links: { self: { href: `/api/users/${USER_ID}/pickup-spots/1` } },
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

function mockGetSelf(user: SelfUserFixture): void {
  server.use(http.get('*/api/users/:id', () => HttpResponse.json(user, { status: 200 })));
}

function mockPickupSpots(spots: PickupSpotFixture[]): void {
  server.use(
    http.get('*/api/users/:id/pickup-spots', () =>
      HttpResponse.json(spots, {
        status: 200,
        headers: { Link: '', 'X-Total-Count': String(spots.length) },
      }),
    ),
  );
}

function renderProfilePage(initialPath = '/profile') {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <AuthProvider>
          <MemoryRouter initialEntries={[initialPath]}>
            <Routes>
              <Route path="/profile" element={<ProfilePage />} />
              <Route path="/login" element={<div data-testid="login-page">login</div>} />
            </Routes>
          </MemoryRouter>
        </AuthProvider>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

/** El input de un campo inline vive dentro de `.profile-inline-field` junto con sus botones. */
function inlineFieldContainer(inputLabel: string): HTMLElement {
  const input = screen.getByLabelText(inputLabel);
  const container = input.closest('.profile-inline-field');
  if (!container) {
    throw new Error(`No se encontró el contenedor inline del campo "${inputLabel}".`);
  }
  return container as HTMLElement;
}

beforeEach(() => {
  setLanguage('es');
  mockPickupSpots([]);
});

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('ProfilePage', () => {
  it('blocks clearing the CBU client-side when bankTransferObligation is true, without calling the API', async () => {
    loginAsSelf();
    mockGetSelf(makeSelfUser({ bankTransferObligation: true, cbu: '0000003100000000000001' }));

    let patchCalls = 0;
    server.use(
      http.patch('*/api/users/:id', async () => {
        patchCalls += 1;
        return HttpResponse.json(makeSelfUser({ bankTransferObligation: true, cbu: '' }), { status: 200 });
      }),
    );

    renderProfilePage();

    const cbuInput = (await screen.findByLabelText('CBU')) as HTMLInputElement;
    expect(cbuInput.value).toBe('0000003100000000000001');

    fireEvent.click(within(inlineFieldContainer('CBU')).getByRole('button', { name: 'Editar' }));
    fireEvent.change(screen.getByLabelText('CBU'), { target: { value: '' } });
    fireEvent.click(within(inlineFieldContainer('CBU')).getByRole('button', { name: 'Confirmar' }));

    expect(
      await screen.findByText(
        'No podés quitar el CBU mientras tengas publicaciones que ofrezcan transferencia o reservas pendientes de cobro por transferencia.',
      ),
    ).toBeInTheDocument();
    expect(patchCalls).toBe(0);
  });

  it('toggling edit -> cancel on an inline field restores the original value without calling the API', async () => {
    loginAsSelf();
    mockGetSelf(makeSelfUser({ name: 'Martín' }));

    let patchCalls = 0;
    server.use(
      http.patch('*/api/users/:id', async () => {
        patchCalls += 1;
        return HttpResponse.json(makeSelfUser({ name: 'Otro Nombre' }), { status: 200 });
      }),
    );

    renderProfilePage();

    const nameInput = (await screen.findByLabelText('Nombre')) as HTMLInputElement;
    expect(nameInput.value).toBe('Martín');

    fireEvent.click(within(inlineFieldContainer('Nombre')).getByRole('button', { name: 'Editar' }));
    fireEvent.change(screen.getByLabelText('Nombre'), { target: { value: 'Cambiado' } });
    expect((screen.getByLabelText('Nombre') as HTMLInputElement).value).toBe('Cambiado');

    fireEvent.click(within(inlineFieldContainer('Nombre')).getByRole('button', { name: 'Cancelar' }));

    expect((screen.getByLabelText('Nombre') as HTMLInputElement).value).toBe('Martín');
    expect(patchCalls).toBe(0);
  });

  it('a photo over 10 MB disables the submit and shows an error, without calling POST /images', async () => {
    loginAsSelf();
    mockGetSelf(makeSelfUser());

    let postImageCalls = 0;
    server.use(
      http.post('*/api/images', () => {
        postImageCalls += 1;
        return new HttpResponse(null, { status: 201, headers: { Location: '/api/images/9999' } });
      }),
    );

    const { container } = renderProfilePage();

    await screen.findByLabelText('Nombre');
    fireEvent.click(screen.getByRole('button', { name: 'Cambiar foto de perfil' }));

    const fileInput = container.querySelector('#profile-photo-input') as HTMLInputElement;
    expect(fileInput).toBeInTheDocument();

    const bigFile = new File(['x'], 'big.png', { type: 'image/png' });
    Object.defineProperty(bigFile, 'size', { value: 11 * 1024 * 1024 });
    fireEvent.change(fileInput, { target: { files: [bigFile] } });

    expect(await screen.findByText('La imagen no puede superar los 10 MB.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Guardar' })).toBeDisabled();
    expect(postImageCalls).toBe(0);
  });

  it('deleting a pickup spot in use (409) shows the error without removing it from the list', async () => {
    loginAsSelf();
    mockGetSelf(makeSelfUser());
    mockPickupSpots([makeSpot({ description: 'Local en el centro de Bariloche' })]);

    server.use(
      http.delete('*/api/users/:id/pickup-spots/:spotId', () =>
        HttpResponse.json(
          [{ errorMessage: 'No se puede eliminar: es el único punto de retiro de alguna de tus publicaciones. Reasignala primero.', errorCode: 'PICKUP_SPOT_CONFLICT' }],
          { status: 409 },
        ),
      ),
    );

    renderProfilePage();

    await screen.findByText('Local en el centro de Bariloche');
    fireEvent.click(screen.getByRole('button', { name: 'Eliminar' }));

    const dialog = await screen.findByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Eliminar' }));

    expect(
      await within(dialog).findByText(/No se puede eliminar/),
    ).toBeInTheDocument();
    expect(screen.getByText('Local en el centro de Bariloche')).toBeInTheDocument();
    expect(
      await screen.findByText(
        'No se puede eliminar: es el único punto de retiro de alguna de tus publicaciones. Reasignala primero.',
        { selector: '.rts-toast__msg' },
      ),
    ).toBeInTheDocument();
  });

  it('updating the name shows a success toast (DS-06, ported from profile/index.jsp flash.nameUpdated)', async () => {
    loginAsSelf();
    mockGetSelf(makeSelfUser({ name: 'Martín' }));

    server.use(
      http.patch('*/api/users/:id', async () =>
        HttpResponse.json(makeSelfUser({ name: 'Otro Nombre' }), { status: 200 }),
      ),
    );

    renderProfilePage();

    await screen.findByLabelText('Nombre');
    fireEvent.click(within(inlineFieldContainer('Nombre')).getByRole('button', { name: 'Editar' }));
    fireEvent.change(screen.getByLabelText('Nombre'), { target: { value: 'Otro Nombre' } });
    fireEvent.click(within(inlineFieldContainer('Nombre')).getByRole('button', { name: 'Confirmar' }));

    expect(await screen.findByText('Nombre actualizado.', { selector: '.rts-toast__msg' })).toBeInTheDocument();
  });

  it('?intent=publish with a missing PICKUP_SPOTS prerequisite auto-scrolls and auto-opens the add-spot card', async () => {
    loginAsSelf();
    mockGetSelf(makeSelfUser({ missingPublishPrerequisites: ['PICKUP_SPOTS'] }));
    mockPickupSpots([]);

    const scrollSpy = vi.fn();
    Element.prototype.scrollIntoView = scrollSpy;

    renderProfilePage('/profile?intent=publish');

    expect(await screen.findByText('Completá estos datos para poder publicar')).toBeInTheDocument();

    await waitFor(() => expect(scrollSpy).toHaveBeenCalled());
    expect(screen.getByPlaceholderText('Ej: Lobby del Hotel Catedral, Bariloche')).toBeInTheDocument();
  });
});
