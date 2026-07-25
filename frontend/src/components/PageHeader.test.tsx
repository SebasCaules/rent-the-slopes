// Tests de comportamiento para PageHeader (W2): composición de H1 + BackLink opcional +
// subtítulo/countText condicionales + slot de acción a la derecha, con navegación real vía `to`.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { PageHeader } from './PageHeader';

afterEach(() => {
  cleanup();
});

describe('PageHeader', () => {
  it('renders the title as an H1', () => {
    render(
      <MemoryRouter>
        <PageHeader title="Mis publicaciones" />
      </MemoryRouter>,
    );

    expect(screen.getByRole('heading', { level: 1, name: 'Mis publicaciones' })).toBeInTheDocument();
  });

  it('omits the subtitle and count line when not provided', () => {
    const { container } = render(
      <MemoryRouter>
        <PageHeader title="Mis publicaciones" />
      </MemoryRouter>,
    );

    expect(container.querySelector('.page-header__subtitle')).toBeNull();
    expect(container.querySelector('.page-header__count')).toBeNull();
  });

  it('renders the subtitle and count line when provided', () => {
    render(
      <MemoryRouter>
        <PageHeader title="Catálogo" subtitle="Explorá el equipo disponible" countText="5 productos encontrados" />
      </MemoryRouter>,
    );

    expect(screen.getByText('Explorá el equipo disponible')).toBeInTheDocument();
    expect(screen.getByText('5 productos encontrados')).toBeInTheDocument();
  });

  it('renders the right-aligned action slot passed as children', () => {
    render(
      <MemoryRouter>
        <PageHeader title="Mis publicaciones">
          <button type="button">Publicar</button>
        </PageHeader>
      </MemoryRouter>,
    );

    expect(screen.getByRole('button', { name: 'Publicar' })).toBeInTheDocument();
  });

  it('does not render a BackLink when backHref is omitted', () => {
    render(
      <MemoryRouter>
        <PageHeader title="Mis publicaciones" />
      </MemoryRouter>,
    );

    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });

  it('renders a BackLink that navigates via `to` when backHref is given', () => {
    render(
      <MemoryRouter initialEntries={['/my-listings/1']}>
        <Routes>
          <Route
            path="/my-listings/1"
            element={<PageHeader title="Detalle" backHref="/my-listings" backText="Volver a mis publicaciones" />}
          />
          <Route path="/my-listings" element={<div data-testid="my-listings-page">Mis publicaciones</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('link', { name: /Volver a mis publicaciones/ }));

    expect(screen.getByTestId('my-listings-page')).toBeInTheDocument();
  });
});
