// Tests de comportamiento para ResetPasswordPage (S-F0.3, `04 V2 §3`): redención
// del token temporal (`POST /auth` Basic email:token), form de password nueva
// (`PATCH /users/{id}`), estado inválido/expirado (`TokenInvalidState`), y la
// rama sin token (pedir el mail, anti-enumeración).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { ResetPasswordPage } from './ResetPasswordPage';
import { getAccess, getRefresh } from '../../auth/tokenStore';
// `AuthNavbar` importa `../../i18n` transitivamente (vía `LangToggle`), lo que
// inicializa el singleton real de i18next. jsdom resuelve `navigator.language`
// a "en-US" por default, así que sin forzar el idioma acá las traducciones
// saldrían en inglés en vez de español — mismo patrón que `i18n.test.ts`.
import i18n from '../../i18n';

const ACCESS_TOKEN = 'reset-temp-access';
const REFRESH_TOKEN = 'reset-temp-refresh';
const USER_ID = 1;
const EMAIL = 'renter@example.com';
const TOKEN = 'reset-token-abc';

/**
 * Stand-in for the real `LoginPage` — it's the one that actually renders the
 * `resetSuccess` confirmation (`LoginPage.tsx`'s `resetSuccessOpen`). This
 * screen's contract is only to navigate there with `state: { resetSuccess:
 * true }`, so the stub surfaces that flag for assertion instead of asserting
 * on `LoginPage`'s own rendering (covered by `LoginPage.test.tsx`).
 */
function LoginStub() {
  const location = useLocation();
  const state = location.state as { resetSuccess?: boolean } | null;
  return <div data-testid="login-page">Login (resetSuccess={String(Boolean(state?.resetSuccess))})</div>;
}

function renderPage(path: string) {
  const queryClient = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[path]}>
        <Routes>
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/login" element={<LoginStub />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

function mockSuccessfulRedemption() {
  server.use(
    http.post('*/api/auth', () =>
      HttpResponse.json(
        { _links: { self: { href: `/api/users/${USER_ID}` } } },
        { status: 200, headers: { 'x-access-token': ACCESS_TOKEN, 'x-refresh-token': REFRESH_TOKEN } },
      ),
    ),
  );
}

beforeEach(async () => {
  await i18n.changeLanguage('es');
});

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('ResetPasswordPage', () => {
  it('redeems the token via POST /auth Basic email:token and shows the new-password form on success', async () => {
    let capturedAuthHeader: string | null = null;
    server.use(
      http.post('*/api/auth', ({ request }) => {
        capturedAuthHeader = request.headers.get('authorization');
        return HttpResponse.json(
          { _links: { self: { href: `/api/users/${USER_ID}` } } },
          { status: 200, headers: { 'x-access-token': ACCESS_TOKEN, 'x-refresh-token': REFRESH_TOKEN } },
        );
      }),
    );

    renderPage(`/reset-password?token=${TOKEN}&email=${encodeURIComponent(EMAIL)}`);

    expect(await screen.findByLabelText('Nueva contraseña')).toBeInTheDocument();
    expect(capturedAuthHeader).toBe(`Basic ${btoa(`${EMAIL}:${TOKEN}`)}`);
    expect(getAccess()).toBe(ACCESS_TOKEN);
    expect(getRefresh()).toBe(REFRESH_TOKEN);
  });

  it('shows TokenInvalidState when the token redemption returns 410', async () => {
    server.use(
      http.post('*/api/auth', () =>
        HttpResponse.json([{ errorMessage: 'Token expirado.', errorCode: 'TOKEN_EXPIRED' }], { status: 410 }),
      ),
    );

    renderPage(`/reset-password?token=${TOKEN}&email=${encodeURIComponent(EMAIL)}`);

    expect(await screen.findByRole('heading', { level: 2, name: 'Restablecer contraseña' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Volver al inicio de sesión' })).toBeInTheDocument();
    expect(screen.queryByLabelText('Nueva contraseña')).not.toBeInTheDocument();
  });

  it('submits the PATCH with the temporary Bearer, no token in the body, clears the temp tokens and navigates to /login with state.resetSuccess (LoginPage shows the confirmation)', async () => {
    mockSuccessfulRedemption();

    let capturedPatchAuthHeader: string | null = null;
    let capturedPatchBody: unknown = null;
    server.use(
      http.patch('*/api/users/:id', async ({ request, params }) => {
        expect(params.id).toBe(String(USER_ID));
        capturedPatchAuthHeader = request.headers.get('authorization');
        capturedPatchBody = await request.json();
        return HttpResponse.json({ id: USER_ID }, { status: 200 });
      }),
    );

    renderPage(`/reset-password?token=${TOKEN}&email=${encodeURIComponent(EMAIL)}`);

    const passwordInput = await screen.findByLabelText('Nueva contraseña');
    const confirmInput = screen.getByLabelText('Repetir contraseña');
    fireEvent.change(passwordInput, { target: { value: 'nueva-clave-123' } });
    fireEvent.change(confirmInput, { target: { value: 'nueva-clave-123' } });
    fireEvent.click(screen.getByRole('button', { name: 'Actualizar contraseña' }));

    expect(await screen.findByTestId('login-page')).toHaveTextContent('resetSuccess=true');

    expect(capturedPatchAuthHeader).toBe(`Bearer ${ACCESS_TOKEN}`);
    expect(capturedPatchBody).toEqual({ password: 'nueva-clave-123' });
    expect(getAccess()).toBeNull();
    expect(getRefresh()).toBeNull();
  });

  it('disables the submit button while the passwords do not match, without calling the API', async () => {
    mockSuccessfulRedemption();

    renderPage(`/reset-password?token=${TOKEN}&email=${encodeURIComponent(EMAIL)}`);

    const passwordInput = await screen.findByLabelText('Nueva contraseña');
    const confirmInput = screen.getByLabelText('Repetir contraseña');
    fireEvent.change(passwordInput, { target: { value: 'nueva-clave-123' } });
    fireEvent.change(confirmInput, { target: { value: 'otra-clave-999' } });

    expect(screen.getByRole('button', { name: 'Actualizar contraseña' })).toBeDisabled();
  });

  it('without a token, rejects an invalid email client-side (mirrors ForgotPasswordForm @Email) and never calls the API', async () => {
    let requestCount = 0;
    server.use(
      http.post('*/api/users', () => {
        requestCount += 1;
        return new HttpResponse(null, { status: 202 });
      }),
    );

    renderPage('/reset-password');

    const emailInput = await screen.findByLabelText('Email');
    fireEvent.change(emailInput, { target: { value: 'not-an-email' } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar enlace' }));

    expect(await screen.findByText('Ingresá un email válido.')).toBeInTheDocument();
    expect(screen.queryByText('¡Enlace enviado!')).not.toBeInTheDocument();
    expect(requestCount).toBe(0);
  });

  it('without a token, rejects an empty email client-side and never calls the API', async () => {
    let requestCount = 0;
    server.use(
      http.post('*/api/users', () => {
        requestCount += 1;
        return new HttpResponse(null, { status: 202 });
      }),
    );

    renderPage('/reset-password');

    fireEvent.click(screen.getByRole('button', { name: 'Enviar enlace' }));

    expect(await screen.findByText('Este campo es obligatorio.')).toBeInTheDocument();
    expect(requestCount).toBe(0);
  });

  it('without a token, shows a form to request the reset email and always shows the neutral success message', async () => {
    let capturedContentType: string | null = null;
    let capturedBody: unknown = null;
    server.use(
      http.post('*/api/users', async ({ request }) => {
        capturedContentType = request.headers.get('content-type');
        capturedBody = await request.json();
        return new HttpResponse(null, { status: 202 });
      }),
    );

    renderPage('/reset-password');

    const emailInput = await screen.findByLabelText('Email');
    fireEvent.change(emailInput, { target: { value: 'someone@example.com' } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar enlace' }));

    expect(await screen.findByText('¡Enlace enviado!')).toBeInTheDocument();
    expect(capturedContentType).toContain('application/vnd.paw.user.token-request.v1+json');
    expect(capturedBody).toEqual({ email: 'someone@example.com' });
  });

  it('without a token, still shows the neutral success message even when the request fails (anti-enumeration)', async () => {
    server.use(http.post('*/api/users', () => HttpResponse.json([{ errorMessage: 'Boom' }], { status: 500 })));

    renderPage('/reset-password');

    const emailInput = await screen.findByLabelText('Email');
    fireEvent.change(emailInput, { target: { value: 'unknown@example.com' } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar enlace' }));

    expect(await screen.findByText('¡Enlace enviado!')).toBeInTheDocument();
  });
});
