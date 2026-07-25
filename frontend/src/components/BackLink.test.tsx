// Tests de comportamiento para BackLink (W2, delta D-b): la navegación interna vía `to` debe
// resolver en un <Link> de React Router que efectivamente navega; `href` sigue soportando un
// destino externo/legacy como <a> plano.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { BackLink } from './BackLink';

afterEach(() => {
  cleanup();
});

describe('BackLink', () => {
  it('renders the visible text and the left-arrow icon', () => {
    render(
      <MemoryRouter>
        <BackLink text="Volver al catálogo" to="/catalog" />
      </MemoryRouter>,
    );

    const link = screen.getByRole('link', { name: /Volver al catálogo/ });
    expect(link).toBeInTheDocument();
    expect(link.querySelector('.bi-arrow-left')).not.toBeNull();
  });

  it('navigates via client-side routing when `to` is set', () => {
    render(
      <MemoryRouter initialEntries={['/from']}>
        <Routes>
          <Route path="/from" element={<BackLink text="Volver" to="/catalog" />} />
          <Route path="/catalog" element={<div data-testid="catalog-page">Catálogo</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('link', { name: 'Volver' }));

    expect(screen.getByTestId('catalog-page')).toBeInTheDocument();
  });

  it('renders a plain anchor with the given href when only `href` is set (no `to`)', () => {
    render(
      <MemoryRouter>
        <BackLink text="Volver" href="https://example.com/help" />
      </MemoryRouter>,
    );

    const link = screen.getByRole('link', { name: /Volver/ });
    expect(link.tagName).toBe('A');
    expect(link).toHaveAttribute('href', 'https://example.com/help');
  });

  it('prefers `to` over `href` when both are set', () => {
    render(
      <MemoryRouter>
        <BackLink text="Volver" to="/internal" href="https://external.example.com" />
      </MemoryRouter>,
    );

    expect(screen.getByRole('link', { name: /Volver/ })).toHaveAttribute('href', '/internal');
  });

  it('applies extra classes and id passed by the caller', () => {
    render(
      <MemoryRouter>
        <BackLink text="Volver" to="/x" className="mb-3" id="back-to-x" />
      </MemoryRouter>,
    );

    const link = screen.getByRole('link', { name: /Volver/ });
    expect(link).toHaveClass('back-link', 'mb-3');
    expect(link).toHaveAttribute('id', 'back-to-x');
  });
});
