// `VerifyEmailSentPage` usa `useSearchParams` (email por query param) y un
// `useMutation` de TanStack Query, así que se monta dentro de un
// `MemoryRouter` + `QueryClientProvider` propios (patrón de
// `routes/auth/ReactivateAccountPage.test.tsx`).
//
// Los textos esperados se resuelven vía `i18n.t(...)` (no se hardcodean en
// español) porque jsdom puede detectar un idioma de browser distinto de
// `FALLBACK_LANGUAGE`.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import i18n from '../../i18n';
import { VerifyEmailSentPage } from './VerifyEmailSentPage';

const TOKEN_REQUEST_MIME = 'application/vnd.paw.user.token-request.v1+json';
const EMAIL = 'renter@example.com';

function t(key: string, options?: Record<string, unknown>): string {
  return i18n.t(key, { ns: 'verifyEmail', ...options });
}

function renderPage(initialEntry = `/verify-email/sent?email=${encodeURIComponent(EMAIL)}`) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <Routes>
          <Route path="/verify-email/sent" element={<VerifyEmailSentPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

afterEach(() => {
  cleanup();
});

describe('VerifyEmailSentPage', () => {
  it('interpolates the ?email= query param into the description text', () => {
    renderPage();

    expect(screen.getByText(t('sent.desc', { email: EMAIL }))).toBeInTheDocument();
  });

  it('resends via POST /users with the token-request MIME and {email}, and always shows the success flash — even for an email that does not exist (anti-enumeración: siempre 202)', async () => {
    let capturedContentType: string | null = null;
    let capturedBody: unknown;
    server.use(
      http.post('*/api/users', async ({ request }) => {
        capturedContentType = request.headers.get('content-type');
        capturedBody = await request.json();
        return new HttpResponse(null, { status: 202 });
      }),
    );

    renderPage(`/verify-email/sent?email=${encodeURIComponent('nobody@example.com')}`);

    fireEvent.click(screen.getByRole('button', { name: t('sent.resend') }));

    const flash = await screen.findByRole('status');
    expect(flash).toHaveTextContent(t('sent.resendSent'));

    expect(capturedContentType).toContain(TOKEN_REQUEST_MIME);
    expect(capturedBody).toEqual({ email: 'nobody@example.com' });
  });
});
