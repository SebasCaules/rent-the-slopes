// Tests de comportamiento para EmptyState (W2, delta D-b): el CTA solo aparece con texto + destino,
// navega vía `to` (React Router) cuando el destino es interno y prioriza `to` sobre `ctaHref`.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { EmptyState } from './EmptyState';

afterEach(() => {
  cleanup();
});

describe('EmptyState', () => {
  it('renders the icon, title and description', () => {
    const { container } = render(
      <MemoryRouter>
        <EmptyState icon="bi-heart" title="Sin favoritos" description="Todavía no guardaste ninguna publicación." />
      </MemoryRouter>,
    );

    expect(container.querySelector('.bi-heart')).not.toBeNull();
    expect(screen.getByRole('heading', { level: 2, name: 'Sin favoritos' })).toBeInTheDocument();
    expect(screen.getByText('Todavía no guardaste ninguna publicación.')).toBeInTheDocument();
  });

  it('omits the description when not provided', () => {
    const { container } = render(
      <MemoryRouter>
        <EmptyState icon="bi-heart" title="Sin favoritos" />
      </MemoryRouter>,
    );

    expect(container.querySelector('.empty-state__desc')).toBeNull();
  });

  it('renders a plain (non text-h2) heading in compact mode', () => {
    render(
      <MemoryRouter>
        <EmptyState icon="bi-heart" title="Sin resultados" compact />
      </MemoryRouter>,
    );

    const heading = screen.getByRole('heading', { level: 2, name: 'Sin resultados' });
    expect(heading).not.toHaveClass('text-h2');
    expect(heading).toHaveClass('empty-state__title');
  });

  it('does not render the CTA when ctaText is missing, even if a destination is set', () => {
    render(
      <MemoryRouter>
        <EmptyState icon="bi-box" title="Sin productos" ctaTo="/publish" />
      </MemoryRouter>,
    );

    expect(screen.queryByRole('link')).not.toBeInTheDocument();
    expect(screen.queryByRole('button')).not.toBeInTheDocument();
  });

  it('does not render the CTA when neither ctaTo nor ctaHref is set, even with ctaText', () => {
    render(
      <MemoryRouter>
        <EmptyState icon="bi-box" title="Sin productos" ctaText="Publicar" />
      </MemoryRouter>,
    );

    expect(screen.queryByRole('link', { name: 'Publicar' })).not.toBeInTheDocument();
  });

  it('renders the CTA as a client-side Link that navigates when ctaTo is set', () => {
    render(
      <MemoryRouter initialEntries={['/favorites']}>
        <Routes>
          <Route
            path="/favorites"
            element={<EmptyState icon="bi-heart" title="Sin favoritos" ctaText="Explorar catálogo" ctaTo="/catalog" />}
          />
          <Route path="/catalog" element={<div data-testid="catalog-page">Catálogo</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('link', { name: 'Explorar catálogo' }));

    expect(screen.getByTestId('catalog-page')).toBeInTheDocument();
  });

  it('renders the CTA as a plain anchor when only ctaHref is set', () => {
    render(
      <MemoryRouter>
        <EmptyState icon="bi-box" title="Sin datos" ctaText="Más info" ctaHref="https://example.com/help" />
      </MemoryRouter>,
    );

    const cta = screen.getByRole('link', { name: 'Más info' });
    expect(cta).toHaveAttribute('href', 'https://example.com/help');
  });

  it('prefers ctaTo over ctaHref when both are set', () => {
    render(
      <MemoryRouter>
        <EmptyState
          icon="bi-box"
          title="Sin datos"
          ctaText="Ir"
          ctaTo="/internal"
          ctaHref="https://external.example.com"
        />
      </MemoryRouter>,
    );

    expect(screen.getByRole('link', { name: 'Ir' })).toHaveAttribute('href', '/internal');
  });
});
