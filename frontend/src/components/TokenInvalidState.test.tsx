// Tests de comportamiento para TokenInvalidState (W2, componente NUEVO — `_ANEXO §4`): renderiza
// título/descripción/CTA resueltos por prop y el CTA navega vía `<Link>` a ctaTo (default "/login").
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { TokenInvalidState } from './TokenInvalidState';

afterEach(() => {
  cleanup();
});

describe('TokenInvalidState', () => {
  it('renders the title, description and CTA label', () => {
    const { container } = render(
      <MemoryRouter>
        <TokenInvalidState title="Enlace inválido" desc="El enlace expiró o ya fue usado." ctaLabel="Volver a iniciar sesión" />
      </MemoryRouter>,
    );

    expect(screen.getByRole('heading', { level: 2, name: 'Enlace inválido' })).toBeInTheDocument();
    expect(screen.getByText('El enlace expiró o ya fue usado.')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Volver a iniciar sesión' })).toBeInTheDocument();
    expect(container.querySelector('.bi-exclamation-circle')).not.toBeNull();
  });

  it('navigates the CTA to the default "/login" route when ctaTo is not provided', () => {
    render(
      <MemoryRouter initialEntries={['/reset-password']}>
        <Routes>
          <Route
            path="/reset-password"
            element={<TokenInvalidState title="Enlace inválido" desc="Ya no es válido." ctaLabel="Ir a login" />}
          />
          <Route path="/login" element={<div data-testid="login-page">Login</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('link', { name: 'Ir a login' }));

    expect(screen.getByTestId('login-page')).toBeInTheDocument();
  });

  it('navigates the CTA to a custom ctaTo when provided', () => {
    render(
      <MemoryRouter initialEntries={['/verify-email']}>
        <Routes>
          <Route
            path="/verify-email"
            element={
              <TokenInvalidState
                title="Enlace inválido"
                desc="Ya no es válido."
                ctaLabel="Reenviar verificación"
                ctaTo="/verify-email/sent"
              />
            }
          />
          <Route path="/verify-email/sent" element={<div data-testid="resend-page">Reenviado</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('link', { name: 'Reenviar verificación' }));

    expect(screen.getByTestId('resend-page')).toBeInTheDocument();
  });
});
