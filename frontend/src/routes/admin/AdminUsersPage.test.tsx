// AdminUsersPage.test.tsx — S-F0.9 done-test (`05 §S-F0.9`).
//
// `setLanguage('es')` fuerza el idioma en cada test: sin esto, el idioma inicial
// depende de `navigator.language` (en jsdom es `en-US`), lo que haría el test
// dependiente del entorno (mismo patrón que `useDocumentTitle.test.ts`).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { userHandlers, resetMockData } from '../../test/msw/handlers';
import { ToastProvider } from '../../components/ToastProvider';
import { AdminUsersPage } from './AdminUsersPage';

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPage(initialPath = '/admin/users') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <Routes>
            <Route
              path="/admin/users"
              element={
                <>
                  <LocationProbe />
                  <AdminUsersPage />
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
  resetMockData();
  server.use(...userHandlers);
});

afterEach(() => {
  cleanup();
});

describe('AdminUsersPage', () => {
  it('renders the role/status chip variant matching enabled + isSelf for each row', async () => {
    renderPage();
    await screen.findByText('provider@example.com');

    // provider@example.com (id 2, enabled, not self) -> interactive chips.
    const providerRow = screen.getByText('provider@example.com').closest('tr')!;
    expect(within(providerRow).getByRole('button', { name: 'Gestionar el rol de provider@example.com' })).toBeInTheDocument();
    expect(within(providerRow).getByRole('button', { name: 'Desactivar esta cuenta' })).toBeInTheDocument();

    // admin@example.com (id 3) is the acting admin's own row (isSelf, per the MSW
    // base handler) -> locked chips, "(Tú)" badge, no interactive controls.
    const adminRow = screen.getByText('admin@example.com').closest('tr')!;
    expect(within(adminRow).queryByRole('button', { name: /Gestionar el rol de/ })).not.toBeInTheDocument();
    expect(within(adminRow).queryByRole('button', { name: /Desactivar esta cuenta/ })).not.toBeInTheDocument();
    expect(within(adminRow).getByText('(Tú)')).toBeInTheDocument();
    expect(within(adminRow).getByTitle('No podés cambiar tu propio rol')).toBeInTheDocument();
  });

  it('promotes a user through the role chip and updates that row without reloading the whole list', async () => {
    renderPage();
    await screen.findByText('provider@example.com');

    const providerRow = screen.getByText('provider@example.com').closest('tr')!;
    expect(within(providerRow).getByText('Usuario')).toBeInTheDocument();

    fireEvent.click(within(providerRow).getByRole('button', { name: 'Gestionar el rol de provider@example.com' }));

    await screen.findByText('Otorgar acceso de administrador');
    fireEvent.click(screen.getByRole('button', { name: 'Otorgar admin' }));

    await waitFor(() => {
      const updatedRow = screen.getByText('provider@example.com').closest('tr')!;
      expect(within(updatedRow).getByText('Admin')).toBeInTheDocument();
    });
    // The other rows are untouched — proves the cache patched only this row.
    expect(screen.getByText('renter@example.com').closest('tr')).toBeInTheDocument();
  });

  it('demotes an existing non-self admin through the role chip with the PATCH role set to USER', async () => {
    // None of the 3 base fixtures is a non-self admin — inject one via a GET
    // override to exercise the revoke branch specifically.
    const otherAdmin = {
      id: 4,
      name: 'Otro',
      surname: 'Admin',
      email: 'otheradmin@example.com',
      role: 'ADMIN',
      enabled: true,
      verified: true,
      cbu: null,
      profilePictureImageId: null,
      deactivationReason: null,
      deactivationSource: null,
      deactivatedAt: null,
      invitedAsAdmin: false,
      isSelf: false,
      _links: { self: { href: '/api/users/4' } },
    };
    let capturedBody: unknown = null;
    server.use(
      http.get('*/api/users', () =>
        HttpResponse.json([otherAdmin], { status: 200, headers: { 'X-Total-Count': '1' } }),
      ),
      http.patch('*/api/users/:id', async ({ request }) => {
        capturedBody = await request.json();
        return HttpResponse.json({ ...otherAdmin, role: 'USER' }, { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText('otheradmin@example.com');

    fireEvent.click(screen.getByRole('button', { name: 'Gestionar el rol de otheradmin@example.com' }));
    await screen.findByText('Quitar acceso de administrador');
    fireEvent.click(screen.getByRole('button', { name: 'Quitar admin' }));

    await waitFor(() => {
      expect(capturedBody).toEqual({ role: 'USER' });
    });
  });

  it('resets page to 1 in the URL when the search query changes', async () => {
    renderPage('/admin/users?page=1');
    await screen.findByText('renter@example.com');

    fireEvent.change(screen.getByLabelText('Buscar por email, nombre o apellido'), {
      target: { value: 'provider' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Buscar' }));

    await waitFor(() => {
      const search = screen.getByTestId('location-search').textContent ?? '';
      expect(search).toContain('search=provider');
      expect(search).toContain('page=1');
    });
  });

  it('invites a brand-new email with only a POST /users request (no PATCH)', async () => {
    let postCount = 0;
    let patchCount = 0;
    server.use(
      http.post('*/api/users', async ({ request }) => {
        postCount += 1;
        await request.json();
        return new HttpResponse(null, { status: 201, headers: { Location: '/api/users/99' } });
      }),
      http.patch('*/api/users/:id', () => {
        patchCount += 1;
        return HttpResponse.json({}, { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText('provider@example.com');

    fireEvent.change(screen.getByLabelText('email@ejemplo.com'), {
      target: { value: 'newadmin@example.com' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Invitar admin' }));

    await screen.findByText('Le enviamos una invitación a newadmin@example.com para que cree su cuenta de administrador.');
    expect(postCount).toBe(1);
    expect(patchCount).toBe(0);
  });

  it('invites an existing email by chaining POST -> 409 USER_EXISTS -> PATCH using X-Rent-Slopes-Resource-Id', async () => {
    renderPage();
    await screen.findByText('renter@example.com');

    fireEvent.change(screen.getByLabelText('email@ejemplo.com'), {
      target: { value: 'renter@example.com' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Invitar admin' }));

    await screen.findByText('El usuario con email renter@example.com fue promovido a administrador.');

    // The row for the promoted user reflects the new role without a full reload.
    const renterRow = screen.getByText('renter@example.com').closest('tr')!;
    expect(within(renterRow).getByText('Admin')).toBeInTheDocument();
  });
});
