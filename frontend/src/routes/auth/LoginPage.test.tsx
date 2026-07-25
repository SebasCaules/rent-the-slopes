// `LoginPage` uses `useNavigate`/`useSearchParams` (react-router-dom) and
// `useTokenRequestMutation` (TanStack Query), so it needs its own
// `MemoryRouter` + `QueryClientProvider` — same pattern as
// `auth/ProtectedRoute.test.tsx` and `components/ErrorPage.integration.test.tsx`.
//
// Expected strings are pulled from the real `i18n` singleton (`login`
// namespace) instead of hardcoded literals: jsdom resolves the browser
// language to whatever Node reports (typically "en"), not necessarily the
// "es" fallback — see the same rationale in `ErrorPage.integration.test.tsx`.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { LoginPage } from './LoginPage';
import { AuthProvider } from '../../auth/AuthContext';
import { getAccess, getRefresh } from '../../auth/tokenStore';
import i18n from '../../i18n';

const ACCESS_TOKEN = 'login-page-access-token';
const REFRESH_TOKEN = 'login-page-refresh-token';
const NEXT_PATH = '/products';

function t(key: string): string {
  return i18n.t(key, { ns: 'login' });
}

function renderLoginPage(initialPath: string, state?: Record<string, unknown>) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  // When a `state` is given, pass a `Partial<Location>` entry instead of a
  // bare path string — this is how `MemoryRouter` seeds `location.state`
  // (mirrors `navigate(path, { state })` from a real caller like
  // `ResetPasswordPage`).
  const initialEntry = state ? { pathname: initialPath, state } : initialPath;
  return render(
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <MemoryRouter initialEntries={[initialEntry]}>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route path={NEXT_PATH} element={<div data-testid="destination">destination</div>} />
            <Route path="/" element={<div data-testid="home">home</div>} />
          </Routes>
        </MemoryRouter>
      </AuthProvider>
    </QueryClientProvider>,
  );
}

function fillAndSubmitLogin(email: string, password: string): void {
  fireEvent.change(screen.getByLabelText(t('email')), { target: { value: email } });
  fireEvent.change(screen.getByLabelText(t('password')), { target: { value: password } });
  fireEvent.click(screen.getByRole('button', { name: t('submit') }));
}

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('LoginPage', () => {
  it('submits Basic auth to POST /api/auth, persists the rotated tokens and navigates to ?next', async () => {
    let capturedAuthHeader: string | null = null;
    server.use(
      http.post('*/api/auth', ({ request }) => {
        capturedAuthHeader = request.headers.get('authorization');
        return HttpResponse.json(
          { _links: { self: { href: '/api/users/1' } } },
          { status: 200, headers: { 'x-access-token': ACCESS_TOKEN, 'x-refresh-token': REFRESH_TOKEN } },
        );
      }),
    );

    renderLoginPage(`/login?next=${encodeURIComponent(NEXT_PATH)}`);
    fillAndSubmitLogin('renter@example.com', 'secret123');

    const destination = await screen.findByTestId('destination');
    expect(destination).toBeInTheDocument();

    expect(capturedAuthHeader).toBe(`Basic ${btoa('renter@example.com:secret123')}`);
    expect(getAccess()).toBe(ACCESS_TOKEN);
    expect(getRefresh()).toBe(REFRESH_TOKEN);
  });

  it('navigates to "/" (not ?next) when no next param is present', async () => {
    server.use(
      http.post('*/api/auth', () =>
        HttpResponse.json(
          {},
          { status: 200, headers: { 'x-access-token': ACCESS_TOKEN, 'x-refresh-token': REFRESH_TOKEN } },
        ),
      ),
    );

    renderLoginPage('/login');
    fillAndSubmitLogin('renter@example.com', 'secret123');

    const home = await screen.findByTestId('home');
    expect(home).toBeInTheDocument();
    expect(getAccess()).toBe(ACCESS_TOKEN);
  });

  it('maps a 401 with errorCode UNVERIFIED to the warning AuthAlert with a CTA to /verify-email/sent', async () => {
    server.use(
      http.post('*/api/auth', () =>
        HttpResponse.json([{ errorMessage: 'not verified', errorCode: 'UNVERIFIED' }], { status: 401 }),
      ),
    );

    renderLoginPage('/login');
    fillAndSubmitLogin('unverified@example.com', 'secret123');

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(t('error.unverified.heading'));
    expect(alert).toHaveTextContent(t('error.unverified.message'));

    const cta = within(alert).getByRole('link', { name: new RegExp(t('error.unverified.cta')) });
    expect(cta.getAttribute('href')).toBe(
      `/verify-email/sent?email=${encodeURIComponent('unverified@example.com')}`,
    );
    expect(getAccess()).toBeNull();
  });

  it('maps a 401 with errorCode DEACTIVATED to the info AuthAlert with a CTA to /account/reactivate', async () => {
    server.use(
      http.post('*/api/auth', () =>
        HttpResponse.json([{ errorMessage: 'deactivated', errorCode: 'DEACTIVATED' }], { status: 401 }),
      ),
    );

    renderLoginPage('/login');
    fillAndSubmitLogin('deactivated@example.com', 'secret123');

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(t('error.deactivated.heading'));

    const cta = within(alert).getByRole('link', { name: new RegExp(t('error.deactivated.cta')) });
    expect(cta.getAttribute('href')).toBe(
      `/account/reactivate?email=${encodeURIComponent('deactivated@example.com')}`,
    );
  });

  it('maps a 401 with errorCode BANNED to the danger AuthAlert with no CTA', async () => {
    server.use(
      http.post('*/api/auth', () =>
        HttpResponse.json([{ errorMessage: 'banned', errorCode: 'BANNED' }], { status: 401 }),
      ),
    );

    renderLoginPage('/login');
    fillAndSubmitLogin('banned@example.com', 'secret123');

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(t('error.banned.heading'));
    expect(alert).toHaveTextContent(t('error.banned.message'));
    expect(within(alert).queryByRole('link')).not.toBeInTheDocument();
  });

  it('falls back to the generic AuthAlert for invalid credentials (no errorCode) and does not navigate', async () => {
    server.use(
      http.post('*/api/auth', () =>
        HttpResponse.json([{ errorMessage: 'Credenciales inválidas.' }], { status: 401 }),
      ),
    );

    renderLoginPage('/login');
    fillAndSubmitLogin('renter@example.com', 'wrong-password');

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent(t('error.heading'));
    expect(alert).toHaveTextContent(t('error.message'));
    expect(within(alert).queryByRole('link')).not.toBeInTheDocument();
    expect(screen.queryByTestId('destination')).not.toBeInTheDocument();
    expect(getAccess()).toBeNull();
  });

  it('opens the forgot-password modal, fires POST /users with the token-request MIME and always shows the success modal (anti-enumeration)', async () => {
    let capturedContentType: string | null = null;
    let capturedBody: unknown = null;
    server.use(
      http.post('*/api/users', async ({ request }) => {
        capturedContentType = request.headers.get('content-type');
        capturedBody = await request.json();
        return new HttpResponse(null, { status: 202 });
      }),
    );

    renderLoginPage('/login');
    fireEvent.click(screen.getByRole('button', { name: t('forgotPassword') }));

    const modal = screen.getByRole('dialog');
    fireEvent.change(within(modal).getByLabelText(t('forgot.email')), {
      target: { value: 'ghost@example.com' },
    });
    fireEvent.click(within(modal).getByRole('button', { name: t('forgot.submit') }));

    await waitFor(() => expect(screen.getByText(t('forgot.sent.title'))).toBeInTheDocument());

    expect(capturedContentType).toBe('application/vnd.paw.user.token-request.v1+json');
    expect(capturedBody).toEqual({ email: 'ghost@example.com' });
    // The forgot-password form itself is gone — only the success FeedbackModal remains
    // open (it also renders role="dialog", so assert there is exactly one left and it's
    // the success one, rather than asserting "no dialog" or matching the shared "Email" label).
    const dialogs = screen.getAllByRole('dialog');
    expect(dialogs).toHaveLength(1);
    expect(within(dialogs[0]).getByText(t('forgot.sent.title'))).toBeInTheDocument();
  });

  it('redirects to ?next without rendering the form when a valid access token already exists (guard)', async () => {
    localStorage.setItem('rts-access-token', ACCESS_TOKEN);

    renderLoginPage(`/login?next=${encodeURIComponent(NEXT_PATH)}`);

    const destination = await screen.findByTestId('destination');
    expect(destination).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: t('submit') })).not.toBeInTheDocument();
  });

  it('redirects to "/" (not the form) when a valid access token already exists and there is no ?next (guard)', async () => {
    localStorage.setItem('rts-access-token', ACCESS_TOKEN);

    renderLoginPage('/login');

    const home = await screen.findByTestId('home');
    expect(home).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: t('submit') })).not.toBeInTheDocument();
  });

  it('validates the forgot-password email format client-side and never calls POST /users for an invalid address', async () => {
    let requestCount = 0;
    server.use(
      http.post('*/api/users', () => {
        requestCount += 1;
        return new HttpResponse(null, { status: 202 });
      }),
    );

    renderLoginPage('/login');
    fireEvent.click(screen.getByRole('button', { name: t('forgotPassword') }));

    const modal = screen.getByRole('dialog');
    fireEvent.change(within(modal).getByLabelText(t('forgot.email')), {
      target: { value: 'not-an-email' },
    });
    fireEvent.click(within(modal).getByRole('button', { name: t('forgot.submit') }));

    expect(await within(modal).findByText(t('validation.emailInvalid'))).toBeInTheDocument();
    expect(requestCount).toBe(0);

    // Editing the field again clears the client-side error immediately.
    fireEvent.change(within(modal).getByLabelText(t('forgot.email')), {
      target: { value: 'still-typing@example.com' },
    });
    expect(within(modal).queryByText(t('validation.emailInvalid'))).not.toBeInTheDocument();
  });

  it('maps a 400 ErrorDto{field:"email"} from POST /users onto the forgot-password modal input', async () => {
    const SERVER_MESSAGE = 'El email no es válido.';
    server.use(
      http.post('*/api/users', () =>
        HttpResponse.json([{ field: 'email', errorMessage: SERVER_MESSAGE }], { status: 400 }),
      ),
    );

    renderLoginPage('/login');
    fireEvent.click(screen.getByRole('button', { name: t('forgotPassword') }));

    const modal = screen.getByRole('dialog');
    fireEvent.change(within(modal).getByLabelText(t('forgot.email')), {
      target: { value: 'someone@example.com' },
    });
    fireEvent.click(within(modal).getByRole('button', { name: t('forgot.submit') }));

    expect(await within(modal).findByText(SERVER_MESSAGE)).toBeInTheDocument();
    // The success modal never opens on a rejected submit.
    expect(screen.queryByText(t('forgot.sent.title'))).not.toBeInTheDocument();

    // Editing the field again clears the server-mapped error too.
    fireEvent.change(within(modal).getByLabelText(t('forgot.email')), {
      target: { value: 'someone-else@example.com' },
    });
    expect(within(modal).queryByText(SERVER_MESSAGE)).not.toBeInTheDocument();
  });

  it('shows the non-dismissable resetSuccess FeedbackModal when navigated here with location.state.resetSuccess', async () => {
    renderLoginPage('/login', { resetSuccess: true });

    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText(t('resetSuccess.title'))).toBeInTheDocument();
    expect(within(dialog).getByText(t('resetSuccess.desc'))).toBeInTheDocument();
    // staticBackdrop: no corner close button, only the CTA dismisses it.
    expect(within(dialog).queryByRole('button', { name: 'Cerrar' })).not.toBeInTheDocument();

    fireEvent.click(within(dialog).getByRole('button', { name: t('resetSuccess.cta') }));
    await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument());
  });

  it('shows an inline info flash for location.state.flash "loggedOut"', () => {
    renderLoginPage('/login', { flash: 'loggedOut' });
    expect(screen.getByRole('alert')).toHaveTextContent(t('loggedOut'));
  });

  it('shows an inline info flash for location.state.flash "registered"', () => {
    renderLoginPage('/login', { flash: 'registered' });
    expect(screen.getByRole('alert')).toHaveTextContent(t('registered'));
  });
});
