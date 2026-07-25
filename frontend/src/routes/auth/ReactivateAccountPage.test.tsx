// `ReactivateAccountPage` usa `useSearchParams` (prefill de `?email=`) y un
// `useMutation` de TanStack Query, así que se monta dentro de un
// `MemoryRouter` + `QueryClientProvider` propios (patrón de
// `routes/LoginPage.test.tsx` + `components/ErrorPage.integration.test.tsx`).
//
// Los textos esperados se resuelven vía `i18n.t(...)` (no se hardcodean en
// español): jsdom puede detectar un idioma de browser distinto de
// `FALLBACK_LANGUAGE` (`components/ErrorPage.integration.test.tsx`), así que
// el test debe seguir siendo válido sin importar qué locale haya quedado
// activo al momento de correr.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
// Side effect: inicializa el singleton i18next antes de que la pantalla
// llame `useTranslation()`, y expone la misma instancia para resolver los
// textos esperados por clave (ver comentario de arriba).
import i18n from '../../i18n';
import { ReactivateAccountPage } from './ReactivateAccountPage';

const TOKEN_REQUEST_MIME = 'application/vnd.paw.user.token-request.v1+json';

function t(key: string, options?: Record<string, unknown>): string {
  return i18n.t(key, { ns: 'reactivate', ...options });
}

function renderPage(initialEntry = '/account/reactivate') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <Routes>
          <Route path="/account/reactivate" element={<ReactivateAccountPage />} />
          <Route path="/login" element={<div data-testid="login-page">login</div>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

afterEach(() => {
  cleanup();
});

describe('ReactivateAccountPage', () => {
  it('prefills the email field from the ?email= query param', () => {
    renderPage('/account/reactivate?email=renter@example.com');

    // exact:false — el label incluye el asterisco + el texto SR "(obligatorio)"
    // como hermanos del texto visible (required=true en TextInput).
    expect(screen.getByLabelText(t('email'), { exact: false })).toHaveValue('renter@example.com');
  });

  it('submits POST /users with the token-request MIME and {email}, then shows the neutral "check your email" notice', async () => {
    let capturedContentType: string | null = null;
    let capturedBody: unknown;
    server.use(
      http.post('*/api/users', async ({ request }) => {
        capturedContentType = request.headers.get('content-type');
        capturedBody = await request.json();
        return new HttpResponse(null, { status: 202 });
      }),
    );

    renderPage('/account/reactivate?email=renter@example.com');

    fireEvent.click(screen.getByRole('button', { name: t('submit') }));

    await screen.findByText(t('sent.title'));

    // MIME correcto + único body {email} — sin token, sin password (00 §7.7).
    expect(capturedContentType).toContain(TOKEN_REQUEST_MIME);
    expect(capturedBody).toEqual({ email: 'renter@example.com' });
    // El aviso neutro interpola el email ingresado.
    expect(screen.getByText(/renter@example\.com/)).toBeInTheDocument();
    // La redención del token vive en /verify-email — esta pantalla no navega ahí.
    expect(screen.queryByTestId('login-page')).not.toBeInTheDocument();
  });

  it('shows the same neutral notice even when the account does not exist (anti-enumeración: siempre 202)', async () => {
    server.use(http.post('*/api/users', () => new HttpResponse(null, { status: 202 })));

    renderPage();

    fireEvent.change(screen.getByLabelText(t('email'), { exact: false }), {
      target: { value: 'nobody@example.com' },
    });
    fireEvent.click(screen.getByRole('button', { name: t('submit') }));

    await screen.findByText(t('sent.title'));
  });

  it('shows an error message and keeps the form when the request fails unexpectedly', async () => {
    server.use(http.post('*/api/users', () => HttpResponse.json([{ errorMessage: 'Boom' }], { status: 500 })));

    renderPage('/account/reactivate?email=renter@example.com');

    fireEvent.click(screen.getByRole('button', { name: t('submit') }));

    const alert = await screen.findByRole('alert');
    expect(alert).toBeInTheDocument();
    expect(screen.queryByText(t('sent.title'))).not.toBeInTheDocument();
  });
});
