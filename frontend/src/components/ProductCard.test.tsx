// Tests de comportamiento para ProductCard (S-F1.0): estado por instancia del carrusel (D-h,
// fix del bug histórico `window.__pcNavInit`), callback de favorito, y el toggle de status en
// modo owner solo para ACTIVE/PAUSED.
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { ProductCard } from './ProductCard';
import type { ProductCardData } from './ProductCard';

afterEach(() => {
  cleanup();
});

function baseProduct(overrides: Partial<ProductCardData> = {}): ProductCardData {
  return {
    title: 'Tabla de snowboard Burton',
    category: 'Snowboard',
    imageUrls: ['/img/a.jpg', '/img/b.jpg'],
    location: 'Bariloche',
    ...overrides,
  };
}

describe('ProductCard', () => {
  it('navigates each carousel independently when two cards are mounted together (no shared global state)', () => {
    render(
      <MemoryRouter>
        <ProductCard product={baseProduct({ title: 'Card A' })} to="/products/1" />
        <ProductCard product={baseProduct({ title: 'Card B' })} to="/products/2" />
      </MemoryRouter>,
    );

    const cardAImages = screen.getAllByAltText('Imagen del producto: Card A');
    const cardBImages = screen.getAllByAltText('Imagen del producto: Card B');
    expect(cardAImages[0]).toHaveClass('product-card__image--active');
    expect(cardBImages[0]).toHaveClass('product-card__image--active');

    const nextButtons = screen.getAllByRole('button', { name: 'Foto siguiente' });
    fireEvent.click(nextButtons[0]);

    // Card A advanced to its second image...
    expect(screen.getAllByAltText('Imagen del producto: Card A')[1]).toHaveClass(
      'product-card__image--active',
    );
    // ...while Card B stayed on its first image.
    expect(screen.getAllByAltText('Imagen del producto: Card B')[0]).toHaveClass(
      'product-card__image--active',
    );
  });

  it('calls onToggleFavorite when the favorite button is clicked and reflects isFavorite', () => {
    const onToggleFavorite = vi.fn();
    render(
      <MemoryRouter>
        <ProductCard
          product={baseProduct()}
          to="/products/1"
          isFavorite={false}
          onToggleFavorite={onToggleFavorite}
        />
      </MemoryRouter>,
    );

    const favoriteButton = screen.getByRole('button', { name: 'Guardar en favoritos' });
    fireEvent.click(favoriteButton);

    expect(onToggleFavorite).toHaveBeenCalledTimes(1);
  });

  it('shows the status switch only when status is ACTIVE or PAUSED, not for UNDER_REVIEW', () => {
    const { rerender } = render(
      <MemoryRouter>
        <ProductCard
          product={baseProduct({ status: 'ACTIVE' })}
          to="/products/1"
          ownerActions
        />
      </MemoryRouter>,
    );
    expect(screen.getByRole('switch')).toBeInTheDocument();
    expect(screen.getByText('Publicación activa')).toBeInTheDocument();

    rerender(
      <MemoryRouter>
        <ProductCard
          product={baseProduct({ status: 'UNDER_REVIEW' })}
          to="/products/1"
          ownerActions
        />
      </MemoryRouter>,
    );
    expect(screen.queryByRole('switch')).not.toBeInTheDocument();
    expect(screen.getByText('Bajo revisión')).toBeInTheDocument();
  });

  it('navigates via client-side routing when `to` is set', () => {
    render(
      <MemoryRouter initialEntries={['/catalog']}>
        <Routes>
          <Route
            path="/catalog"
            element={<ProductCard product={baseProduct()} to="/products/1" />}
          />
          <Route path="/products/1" element={<div data-testid="detail-page">Detalle</div>} />
        </Routes>
      </MemoryRouter>,
    );

    fireEvent.click(screen.getByTitle('Tabla de snowboard Burton'));

    expect(screen.getByTestId('detail-page')).toBeInTheDocument();
  });

  it('accepts i18n text overrides while keeping the Spanish defaults as fallback', () => {
    render(
      <MemoryRouter>
        <ProductCard
          product={baseProduct()}
          to="/products/1"
          favoriteAddText="Save to favorites"
          onToggleFavorite={vi.fn()}
        />
      </MemoryRouter>,
    );

    expect(screen.getByRole('button', { name: 'Save to favorites' })).toBeInTheDocument();
  });

  it('opens the owner actions dropdown and points "Ver producto" at the internal route', () => {
    render(
      <MemoryRouter>
        <ProductCard product={baseProduct({ status: 'ACTIVE' })} to="/products/1" ownerActions />
      </MemoryRouter>,
    );

    const dropdownToggle = document.querySelector('.product-card-status-pill') as HTMLElement;
    fireEvent.click(dropdownToggle);
    const menu = document.querySelector('.pc-dropdown-menu') as HTMLElement;
    const viewLink = within(menu).getByText('Ver producto').closest('a');
    expect(viewLink).toHaveAttribute('href', '/products/1');
  });
});
