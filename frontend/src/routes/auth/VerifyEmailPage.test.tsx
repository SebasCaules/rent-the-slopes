// `VerifyEmailPage` redime el token al montar (`useEffect`) contra
// `POST /auth` con Basic email:token, así que se monta dentro de un
// `MemoryRouter` + `QueryClientProvider` propios (patrón de
// `routes/auth/ReactivateAccountPage.test.tsx`). Éxito → login automático,
// `navigate('/')` sin interacción (`04 §4` pantalla 4) — se stubea `/` con un
// sentinel para poder afirmar el redirect. `410` → `TokenInvalidState` con el
// mismo CTA "volver al login" que `reset-password-invalid.jsp` — se stubea
// `/login` con otro sentinel.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import i18n from '../../i18n';
import { VerifyEmailPage } from './VerifyEmailPage';
import { getAccess, getRefresh } from '../../auth/tokenStore';

const EMAIL = 'renter@example.com';
const TOKEN = 'verify-token-abc123';
const ACCESS_TOKEN = 'verify-access-789';
const REFRESH_TOKEN = 'verify-refresh-987';
const HOME_SENTINEL = 'home-page-sentinel';
const LOGIN_SENTINEL = 'login-page-sentinel';

function t(key: string, options?: Record<string, unknown>): string {
  return i18n.t(key, { ns: 'verifyEmail', ...options });
}

function renderPage(initialEntry = `/verify-email?token=${TOKEN}&email=${encodeURIComponent(EMAIL)}`) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <Routes>
          <Route path="/verify-email" element={<VerifyEmailPage />} />
          <Route path="/" element={<div>{HOME_SENTINEL}</div>} />
          <Route path="/login" element={<div>{LOGIN_SENTINEL}</div>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('VerifyEmailPage', () => {
  it('shows a loading state, redeems the token on mount, then auto-redirects to / with tokens persisted (login automático)', async () => {
    server.use(
      http.post('*/api/auth', ({ request }) => {
        expect(request.headers.get('authorization')).toBe(`Basic ${btoa(`${EMAIL}:${TOKEN}`)}`);
        return HttpResponse.json(
          {},
          { status: 200, headers: { 'x-access-token': ACCESS_TOKEN, 'x-refresh-token': REFRESH_TOKEN } },
        );
      }),
    );

    renderPage();

    // Mientras la redención resuelve, no hay flash de form vacío ni de éxito prematuro.
    expect(screen.getByText(t('verifying.title'))).toBeInTheDocument();

    await screen.findByText(HOME_SENTINEL);
    expect(getAccess()).toBe(ACCESS_TOKEN);
    expect(getRefresh()).toBe(REFRESH_TOKEN);
  });

  it('shows TokenInvalidState on a 410, with a CTA back to /login', async () => {
    server.use(
      http.post('*/api/auth', () =>
        HttpResponse.json([{ errorMessage: 'Token expirado.', errorCode: 'TOKEN_EXPIRED' }], { status: 410 }),
      ),
    );

    renderPage();

    await screen.findByText(t('invalid.title'));
    expect(getAccess()).toBeNull();

    const cta = screen.getByRole('link', { name: t('invalid.cta') });
    expect(cta).toHaveAttribute('href', '/login');

    fireEvent.click(cta);

    await screen.findByText(LOGIN_SENTINEL);
  });

  it('treats a malformed link (missing token or email) as invalid without ever calling POST /auth', () => {
    let called = false;
    server.use(
      http.post('*/api/auth', () => {
        called = true;
        return HttpResponse.json(
          {},
          { status: 200, headers: { 'x-access-token': 'x', 'x-refresh-token': 'y' } },
        );
      }),
    );

    renderPage('/verify-email?token=abc');

    expect(screen.getByText(t('invalid.title'))).toBeInTheDocument();
    expect(called).toBe(false);
  });
});
