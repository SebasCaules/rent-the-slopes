// `LoginPage` usa `useNavigate`/`useSearchParams` de react-router-dom, así
// que se monta dentro de un `MemoryRouter` propio (no el `BrowserRouter` de
// `App.tsx`) con `initialEntries=['/login?next=...']`, igual que el patrón de
// `auth/ProtectedRoute.test.tsx`.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { http, HttpResponse } from 'msw';
import { server } from '../test/setup';
import { LoginPage } from './LoginPage';
import { AuthProvider } from '../auth/AuthContext';
import { getAccess, getRefresh } from '../auth/tokenStore';

const ACCESS_TOKEN = 'login-page-access-token';
const REFRESH_TOKEN = 'login-page-refresh-token';
const NEXT_PATH = '/products';

function renderLoginPage() {
  return render(
    <AuthProvider>
      <MemoryRouter initialEntries={[`/login?next=${encodeURIComponent(NEXT_PATH)}`]}>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path={NEXT_PATH} element={<div data-testid="destination">destination</div>} />
        </Routes>
      </MemoryRouter>
    </AuthProvider>,
  );
}

function fillAndSubmit(email: string, password: string): void {
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: email } });
  fireEvent.change(screen.getByLabelText('Contraseña'), { target: { value: password } });
  fireEvent.click(screen.getByRole('button', { name: 'Iniciar sesión' }));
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
          {
            status: 200,
            headers: { 'x-access-token': ACCESS_TOKEN, 'x-refresh-token': REFRESH_TOKEN },
          },
        );
      }),
    );

    renderLoginPage();
    fillAndSubmit('renter@example.com', 'secret123');

    const destination = await screen.findByTestId('destination');
    expect(destination).toBeInTheDocument();

    expect(capturedAuthHeader).toBe(`Basic ${btoa('renter@example.com:secret123')}`);
    expect(getAccess()).toBe(ACCESS_TOKEN);
    expect(getRefresh()).toBe(REFRESH_TOKEN);
  });

  it('shows an error and does not navigate when the credentials are rejected', async () => {
    server.use(
      http.post('*/api/auth', () =>
        HttpResponse.json([{ errorMessage: 'Credenciales inválidas.' }], { status: 401 }),
      ),
    );

    renderLoginPage();
    fillAndSubmit('renter@example.com', 'wrong-password');

    const alert = await screen.findByRole('alert');
    expect(alert).toBeInTheDocument();
    expect(screen.queryByTestId('destination')).not.toBeInTheDocument();
    expect(getAccess()).toBeNull();
    expect(getRefresh()).toBeNull();
  });
});
