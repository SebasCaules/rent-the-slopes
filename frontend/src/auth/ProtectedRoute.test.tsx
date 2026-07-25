import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useSearchParams } from 'react-router-dom';
import { ProtectedRoute } from './ProtectedRoute';
import * as tokenStore from './tokenStore';

const PROTECTED_PATH = '/admin/dashboard';

// JWT de prueba: header.payload.signature con `btoa` sobre JSON — sin firma
// real (la firma no se valida client-side). El claim primario asumido es
// `roles` (array de `ROLE_*`, igual que `01 §3.2 JwtTokenService`).
function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function LoginProbe() {
  const [searchParams] = useSearchParams();
  return (
    <div data-testid="login-page" data-next={searchParams.get('next') ?? ''}>
      login
    </div>
  );
}

function renderAtProtectedPath() {
  return render(
    <MemoryRouter initialEntries={[PROTECTED_PATH]}>
      <Routes>
        <Route path="/login" element={<LoginProbe />} />
        <Route element={<ProtectedRoute role="ADMIN" />}>
          <Route path={PROTECTED_PATH} element={<div data-testid="admin-page">admin</div>} />
        </Route>
      </Routes>
    </MemoryRouter>,
  );
}

afterEach(() => {
  // `vite.config.ts` corre con `test.globals: false`, así que el auto-cleanup
  // de `@testing-library/react` (que depende de un `afterEach` global) no se
  // registra solo — hay que invocarlo explícitamente para desmontar entre tests.
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('ProtectedRoute', () => {
  it('redirects to /login?next=<ruta actual> when there is no token', () => {
    renderAtProtectedPath();

    const loginPage = screen.getByTestId('login-page');
    expect(loginPage).toBeInTheDocument();
    expect(loginPage.dataset.next).toBe(PROTECTED_PATH);
    expect(screen.queryByTestId('forbidden-fallback')).not.toBeInTheDocument();
    expect(screen.queryByTestId('admin-page')).not.toBeInTheDocument();
  });

  it('renders the 403 fallback without navigating when the role is insufficient', () => {
    tokenStore.setAccess(makeToken({ sub: 'renter@example.com', roles: ['ROLE_USER'] }));

    renderAtProtectedPath();

    expect(screen.getByTestId('forbidden-fallback')).toBeInTheDocument();
    expect(screen.queryByTestId('login-page')).not.toBeInTheDocument();
    expect(screen.queryByTestId('admin-page')).not.toBeInTheDocument();
  });

  it('renders the protected children when the token carries the required role', () => {
    tokenStore.setAccess(makeToken({ sub: 'admin@example.com', roles: ['ROLE_ADMIN'] }));

    renderAtProtectedPath();

    expect(screen.getByTestId('admin-page')).toBeInTheDocument();
    expect(screen.queryByTestId('login-page')).not.toBeInTheDocument();
    expect(screen.queryByTestId('forbidden-fallback')).not.toBeInTheDocument();
  });
});
