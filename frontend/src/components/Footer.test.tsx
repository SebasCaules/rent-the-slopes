import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { Footer } from './Footer';

afterEach(() => {
  cleanup();
});

function renderFooter(props: Parameters<typeof Footer>[0] = {}) {
  return render(
    <MemoryRouter>
      <Footer {...props} />
    </MemoryRouter>,
  );
}

describe('Footer', () => {
  it('renders the brand block with default Spanish copy', () => {
    renderFooter();
    expect(screen.getByText('RENT THE SLOPES')).toBeInTheDocument();
    expect(
      screen.getByText('Plataforma de alquiler de equipamiento para deportes de nieve en Argentina.'),
    ).toBeInTheDocument();
    expect(
      screen.getByText('© 2026 Rent The Slopes. Todos los derechos reservados.'),
    ).toBeInTheDocument();
  });

  it('renders the three link columns with their default routes', () => {
    renderFooter();

    expect(screen.getByText('Inicio').closest('a')).toHaveAttribute('href', '/');
    expect(screen.getByText('Catálogo').closest('a')).toHaveAttribute('href', '/products');
    expect(screen.getByText('Publicar').closest('a')).toHaveAttribute('href', '/publish');

    expect(screen.getByText('Mi perfil').closest('a')).toHaveAttribute('href', '/profile');
    expect(screen.getByText('Favoritos').closest('a')).toHaveAttribute('href', '/favorites');
    expect(screen.getByText('Mi historial').closest('a')).toHaveAttribute('href', '/history');

    expect(screen.getByText('Mis reservas').closest('a')).toHaveAttribute('href', '/dashboard/rents');
    expect(screen.getByText('Reservas recibidas').closest('a')).toHaveAttribute(
      'href',
      '/dashboard/received',
    );
    expect(screen.getByText('Mis publicaciones').closest('a')).toHaveAttribute('href', '/my-listings');
  });

  it('lets a caller override link destinations and labels', () => {
    renderFooter({ catalogHref: '/catalogo', catalogLabel: 'Catalog' });
    expect(screen.getByText('Catalog').closest('a')).toHaveAttribute('href', '/catalogo');
  });

  it('lets a caller override the column headings and copyright', () => {
    renderFooter({
      exploreTitle: 'Explore',
      accountTitle: 'My account',
      rentalsTitle: 'Rentals',
      copyright: '© 2026 Custom',
    });

    expect(screen.getByText('Explore')).toBeInTheDocument();
    expect(screen.getByText('My account')).toBeInTheDocument();
    expect(screen.getByText('Rentals')).toBeInTheDocument();
    expect(screen.getByText('© 2026 Custom')).toBeInTheDocument();
  });

  it('renders the logo with the given alt text and src', () => {
    renderFooter({ logoUrl: '/assets/custom-logo.png', logoAlt: 'Custom alt' });
    const img = screen.getByAltText('Custom alt');
    expect(img).toHaveAttribute('src', '/assets/custom-logo.png');
  });

  it('does not render a global toast container (FX-16 — owned by ToastProvider)', () => {
    renderFooter();
    expect(document.getElementById('rts-toast-container')).not.toBeInTheDocument();
  });
});
