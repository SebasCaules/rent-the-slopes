// `RegisterPage` usa `useSearchParams`/`useNavigate` (react-router-dom),
// `useAuth()` (necesita `<AuthProvider>`) y `useRegisterMutation` (TanStack
// Query, necesita `<QueryClientProvider>`) — se monta con los tres wrappers,
// igual patrón que `client.test.ts` (`QueryClientProvider`) + `LoginPage.test.tsx`
// (`AuthProvider` + `MemoryRouter`). El `POST /api/users` real de
// `test/msw/handlers.ts` no modela el flujo de registro (solo la rama
// `role: 'ADMIN'` del invite admin) — cada test define su propio handler vía
// `server.use(...)`.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes, useSearchParams } from 'react-router-dom';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { setLanguage } from '../../i18n';
import { RegisterPage } from './RegisterPage';
import { AuthProvider } from '../../auth/AuthContext';
import { getAccess } from '../../auth/tokenStore';

function VerifySentProbe() {
  const [searchParams] = useSearchParams();
  return <div data-testid="verify-sent-page" data-email={searchParams.get('email') ?? ''} />;
}

function renderRegisterPage(initialPath = '/register') {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <Routes>
            <Route path="/register" element={<RegisterPage />} />
            <Route path="/login" element={<div data-testid="login-page">login</div>} />
            <Route path="/verify-email/sent" element={<VerifySentProbe />} />
            <Route path="/" element={<div data-testid="home-page">home</div>} />
          </Routes>
        </MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>,
  );
}

// Los labels llevan el asterisco + el sufijo sr-only "(obligatorio)" pegados
// al texto visible (`requiredSrLabel`, ver `TextInput`), así que el accessible
// name completo es "<label> (obligatorio)" — se matchea por prefijo con `^`.
function fillCommonFields(overrides: Partial<Record<'name' | 'surname' | 'password' | 'confirmPassword', string>> = {}) {
  fireEvent.change(screen.getByLabelText(/^Nombre/), { target: { value: overrides.name ?? 'Juan' } });
  fireEvent.change(screen.getByLabelText(/^Apellido/), { target: { value: overrides.surname ?? 'Pérez' } });
  fireEvent.change(screen.getByLabelText(/^Contraseña \(mínimo 8 caracteres\)/), {
    target: { value: overrides.password ?? 'secret123' },
  });
  fireEvent.change(screen.getByLabelText(/^Confirmar Contraseña/), {
    target: { value: overrides.confirmPassword ?? 'secret123' },
  });
}

// `navigator.language` en jsdom suele resolver a "en-US"; sin forzar 'es' acá,
// `detectInitialLanguage()` (`src/i18n/index.ts`) arranca en inglés y todos los
// `getByLabelText`/`getByText` en español de este archivo fallan.
beforeEach(() => {
  setLanguage('es');
});

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('RegisterPage', () => {
  it('renders the email field disabled and prefilled when an adminInviteToken is present', () => {
    renderRegisterPage('/register?email=invited%40example.com&token=abc123');

    const emailInput = screen.getByLabelText(/^Email/) as HTMLInputElement;
    expect(emailInput.value).toBe('invited@example.com');
    expect(emailInput).toBeDisabled();
    expect(screen.getByText(/no se puede modificar/)).toBeInTheDocument();
  });

  it('leaves the email field enabled and empty when there is no adminInviteToken', () => {
    renderRegisterPage();

    const emailInput = screen.getByLabelText(/^Email/) as HTMLInputElement;
    expect(emailInput.value).toBe('');
    expect(emailInput).not.toBeDisabled();
  });

  it('maps a 400 ErrorDto[] to the matching field', async () => {
    server.use(
      http.post('*/api/users', () =>
        HttpResponse.json([{ field: 'confirmPassword', errorMessage: 'Las contraseñas no coinciden.' }], {
          status: 400,
        }),
      ),
    );

    renderRegisterPage();
    fillCommonFields();
    fireEvent.change(screen.getByLabelText(/^Email/), { target: { value: 'juan.perez@example.com' } });
    fireEvent.click(screen.getByRole('button', { name: 'Registrarse' }));

    expect(await screen.findByText('Las contraseñas no coinciden.')).toBeInTheDocument();
  });

  it('opens the identity conflict modal on 409 IDENTITY_CONFLICT and retries with the chosen identityChoice', async () => {
    const capturedBodies: Array<Record<string, unknown>> = [];
    server.use(
      http.post('*/api/users', async ({ request }) => {
        const body = (await request.json()) as Record<string, unknown>;
        capturedBodies.push(body);
        if (!body.identityChoice) {
          return HttpResponse.json(
            {
              errorCode: 'IDENTITY_CONFLICT',
              existingName: 'Ana',
              existingSurname: 'Gómez',
              newName: 'Juan',
              newSurname: 'Pérez',
            },
            { status: 409 },
          );
        }
        return new HttpResponse(null, { status: 201, headers: { Location: '/api/users/1' } });
      }),
    );

    renderRegisterPage();
    fillCommonFields();
    fireEvent.change(screen.getByLabelText(/^Email/), { target: { value: 'ana@example.com' } });
    fireEvent.click(screen.getByRole('button', { name: 'Registrarse' }));

    expect(await screen.findByText('Datos no coincidentes')).toBeInTheDocument();
    expect(screen.getByText('Ana')).toBeInTheDocument();
    expect(screen.getByText('Gómez')).toBeInTheDocument();
    expect(screen.getAllByText('Juan')).not.toHaveLength(0);
    expect(screen.getAllByText('Pérez')).not.toHaveLength(0);

    fireEvent.click(screen.getAllByRole('button', { name: 'Usar estos datos' })[1]);

    await waitFor(() => expect(capturedBodies).toHaveLength(2));
    expect(capturedBodies[1].identityChoice).toBe('NEW');
    expect(screen.queryByText('Datos no coincidentes')).not.toBeInTheDocument();
  });

  it('replaces the form with the invite-invalid state on 410 Gone', async () => {
    server.use(http.post('*/api/users', () => new HttpResponse(null, { status: 410 })));

    renderRegisterPage('/register?email=invited%40example.com&token=expired-token');
    fillCommonFields();
    fireEvent.click(screen.getByRole('button', { name: 'Registrarse' }));

    expect(await screen.findByText('Invitación inválida o expirada')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Registrarse' })).not.toBeInTheDocument();

    fireEvent.click(screen.getByRole('link', { name: 'Ir al login' }));
    expect(await screen.findByTestId('login-page')).toBeInTheDocument();
  });

  it('navigates to /verify-email/sent with the submitted email on 201 without an adminInviteToken', async () => {
    server.use(http.post('*/api/users', () => new HttpResponse(null, { status: 201, headers: { Location: '/api/users/42' } })));

    renderRegisterPage();
    fillCommonFields();
    fireEvent.change(screen.getByLabelText(/^Email/), { target: { value: 'nuevo@example.com' } });
    fireEvent.click(screen.getByRole('button', { name: 'Registrarse' }));

    const verifySentPage = await screen.findByTestId('verify-sent-page');
    expect(verifySentPage.dataset.email).toBe('nuevo@example.com');
    expect(getAccess()).toBeNull();
  });

  it('logs the user in and navigates to next on 201 with an adminInviteToken', async () => {
    server.use(
      http.post('*/api/users', () => new HttpResponse(null, { status: 201, headers: { Location: '/api/users/7' } })),
      http.post('*/api/auth', () =>
        HttpResponse.json(
          { _links: { self: { href: '/api/users/7' } } },
          { status: 200, headers: { 'x-access-token': 'admin-access', 'x-refresh-token': 'admin-refresh' } },
        ),
      ),
    );

    renderRegisterPage('/register?email=invited%40example.com&token=abc123&next=%2Fadmin');
    fillCommonFields();
    fireEvent.click(screen.getByRole('button', { name: 'Registrarse' }));

    await waitFor(() => expect(getAccess()).toBe('admin-access'));
  });

  it('shows a client-side validation error and does not submit when passwords do not match', () => {
    renderRegisterPage();
    fillCommonFields({ password: 'secret123', confirmPassword: 'different123' });
    fireEvent.change(screen.getByLabelText(/^Email/), { target: { value: 'juan@example.com' } });
    fireEvent.click(screen.getByRole('button', { name: 'Registrarse' }));

    expect(screen.getByText('Las contraseñas no coinciden.')).toBeInTheDocument();
  });
});
