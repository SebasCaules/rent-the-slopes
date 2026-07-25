// Tests de comportamiento para LocationCard (V4, delta D-b): el CTA navega vía `to` (React Router
// `<Link>`), no un <a> plano — el destino es siempre el catálogo interno de la location.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { LocationCard } from './LocationCard';

afterEach(() => {
  cleanup();
});

describe('LocationCard', () => {
  it('renders the location name as the title and image alt', () => {
    render(
      <MemoryRouter>
        <LocationCard name="Bariloche" imageUrl="/assets/images/locations/bariloche.jpg" to="/products?location=bariloche" />
      </MemoryRouter>,
    );

    expect(screen.getByRole('heading', { name: 'Bariloche' })).toBeInTheDocument();
    expect(screen.getByRole('img', { name: 'Bariloche' })).toHaveAttribute(
      'src',
      '/assets/images/locations/bariloche.jpg',
    );
  });

  it('renders the default CTA label "Explorar catálogo"', () => {
    render(
      <MemoryRouter>
        <LocationCard name="Bariloche" imageUrl="/img.jpg" to="/products?location=bariloche" />
      </MemoryRouter>,
    );

    expect(screen.getByRole('link', { name: 'Explorar catálogo' })).toBeInTheDocument();
  });

  it('renders a custom CTA label when given', () => {
    render(
      <MemoryRouter>
        <LocationCard name="Bariloche" imageUrl="/img.jpg" to="/products?location=bariloche" ctaText="Explore catalog" />
      </MemoryRouter>,
    );

    expect(screen.getByRole('link', { name: 'Explore catalog' })).toBeInTheDocument();
  });

  it('navigates via client-side routing when the CTA is clicked', () => {
    render(
      <MemoryRouter initialEntries={['/']}>
        <Routes>
          <Route
            path="/"
            element={<LocationCard name="Bariloche" imageUrl="/img.jpg" to="/products?location=bariloche" />}
          />
          <Route path="/products" element={<div data-testid="catalog-page">Catálogo</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByRole('link', { name: 'Explorar catálogo' }));

    expect(screen.getByTestId('catalog-page')).toBeInTheDocument();
  });
});
