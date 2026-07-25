import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { Navbar } from './Navbar';
import type { NavbarUser } from './Navbar';
import * as tokenStore from '../auth/tokenStore';

// LangToggle imports `../i18n` (owned by a parallel worker and possibly not
// on disk yet) — mocked so Navbar's own tests don't depend on it landing.
vi.mock('../i18n', () => ({
  setLanguage: vi.fn(),
  default: {
    language: 'es',
    on: () => {},
    off: () => {},
  },
}));

const LOGGED_USER: NavbarUser = {
  name: 'Ana',
  surname: 'Gómez',
  email: 'ana@example.com',
};

// JWT de prueba: header.payload.signature con `btoa` sobre JSON — sin firma
// real (Navbar no la valida; es UX-only, mismo patrón que ProtectedRoute).
function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function renderNavbar(ui: React.ReactElement, initialEntry = '/') {
  return render(<MemoryRouter initialEntries={[initialEntry]}>{ui}</MemoryRouter>);
}

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('Navbar', () => {
  it('renders the logged-out state with a login link and no profile dropdown', () => {
    renderNavbar(<Navbar />);

    expect(screen.getByText('Iniciar Sesión').closest('a')).toHaveAttribute('href', '/login');
    expect(screen.queryByRole('button', { name: /Ana/ })).not.toBeInTheDocument();
  });

  it('renders the profile dropdown trigger with the user name when logged in', () => {
    renderNavbar(<Navbar user={LOGGED_USER} />);

    expect(screen.getByText('Ana')).toBeInTheDocument();
    expect(screen.queryByText('Iniciar Sesión')).not.toBeInTheDocument();
  });

  it('marks the "home" nav link active when the current route is "/"', () => {
    renderNavbar(<Navbar />, '/');

    expect(screen.getByText('Inicio').closest('a')?.className).toContain('active');
    expect(screen.getByText('Catálogo').closest('a')?.className).not.toContain('active');
  });

  it('marks the "catalog" nav link active when the current route is under /products', () => {
    renderNavbar(<Navbar />, '/products?location=BARILOCHE');

    expect(screen.getByText('Catálogo').closest('a')?.className).toContain('active');
    expect(screen.getByText('Inicio').closest('a')?.className).not.toContain('active');
  });

  it('marks the "publish" nav link active when the current route is /publish', () => {
    renderNavbar(<Navbar />, '/publish');

    expect(screen.getByText('Publicar').closest('a')?.className).toContain('active');
  });

  it('marks the profile dropdown trigger active when the current route is under /profile', () => {
    renderNavbar(<Navbar user={LOGGED_USER} />, '/profile');

    const trigger = screen.getByText('Ana').closest('a');
    expect(trigger?.className).toContain('active');
  });

  it('does not render the admin menu block when there is no token', () => {
    renderNavbar(<Navbar user={LOGGED_USER} />);

    expect(screen.queryByText('Admin')).not.toBeInTheDocument();
  });

  it('does not render the admin menu block when the token role is not ADMIN', () => {
    tokenStore.setAccess(makeToken({ sub: 'renter@example.com', roles: ['ROLE_USER'] }));

    renderNavbar(<Navbar user={LOGGED_USER} />);

    expect(screen.queryByText('Admin')).not.toBeInTheDocument();
  });

  it('renders the admin menu block when the token carries the ADMIN role', () => {
    tokenStore.setAccess(makeToken({ sub: 'admin@example.com', roles: ['ROLE_ADMIN'] }));

    renderNavbar(<Navbar user={LOGGED_USER} />);

    expect(screen.getByText('Admin').closest('a')).toHaveAttribute('href', '/admin/users');
  });

  it('renders the notification dot on the avatar when any counter flag is set', () => {
    renderNavbar(<Navbar user={LOGGED_USER} counters={{ profile: true }} />);

    expect(screen.getByLabelText('Hay acciones pendientes')).toBeInTheDocument();
  });

  it('does not render the avatar notification dot when no counter flag is set', () => {
    renderNavbar(<Navbar user={LOGGED_USER} counters={{}} />);

    expect(screen.queryByLabelText('Hay acciones pendientes')).not.toBeInTheDocument();
  });

  it('renders the fixed nav links pointing at their real routes', () => {
    renderNavbar(<Navbar user={LOGGED_USER} />);

    expect(screen.getByText('Mi perfil').closest('a')).toHaveAttribute('href', '/profile');
    expect(screen.getByText('Mis publicaciones').closest('a')).toHaveAttribute('href', '/my-listings');
    expect(screen.getByText('Mis reservas').closest('a')).toHaveAttribute('href', '/dashboard/rents');
    expect(screen.getByText('Reservas recibidas').closest('a')).toHaveAttribute(
      'href',
      '/dashboard/received',
    );
    expect(screen.getByText('Mis favoritos').closest('a')).toHaveAttribute('href', '/favorites');
    expect(screen.getByText('Mi historial').closest('a')).toHaveAttribute('href', '/history');
  });

  it('calls onLogout when the logout form is submitted', () => {
    const onLogout = vi.fn();
    renderNavbar(<Navbar user={LOGGED_USER} onLogout={onLogout} />);

    const form = screen.getByText('Cerrar Sesión').closest('form');
    expect(form).not.toBeNull();
    fireEvent.submit(form as HTMLFormElement);

    expect(onLogout).toHaveBeenCalledTimes(1);
  });

  it('lets a caller override link destinations and labels', () => {
    renderNavbar(<Navbar catalogHref="/catalogo" catalogLabel="Catalog" />);

    expect(screen.getByText('Catalog').closest('a')).toHaveAttribute('href', '/catalogo');
  });
});
