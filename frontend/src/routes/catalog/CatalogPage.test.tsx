// CatalogPage.test.tsx — S-F1.2 done-test (`05 §S-F1.2`). `setLanguage('es')` pins the
// locale so assertions don't depend on `navigator.language` (jsdom defaults to en-US),
// same pattern as `AdminUsersPage.test.tsx`.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { productHandlers, locationHandlers, resetMockData } from '../../test/msw/handlers';
import { paginationHeaders, products } from '../../test/msw/fixtures';
import type { ProductDto } from '../../test/msw/fixtures';
import { CatalogPage } from './CatalogPage';

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPage(initialPath = '/products') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route
            path="/products"
            element={
              <>
                <LocationProbe />
                <CatalogPage />
              </>
            }
          />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

function currentSearch(): string {
  return screen.getByTestId('location-search').textContent ?? '';
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  server.use(...productHandlers, ...locationHandlers);
});

afterEach(() => {
  cleanup();
});

describe('CatalogPage', () => {
  it('renders only ACTIVE products by default and no pagination for a short list', async () => {
    renderPage();

    await screen.findByText('Campera de esquí premium');
    expect(screen.getByText('Botas de esquí talle 42')).toBeInTheDocument();
    expect(screen.getByText('Set de esquís all-mountain')).toBeInTheDocument();
    expect(screen.getByText('Pantalón de nieve talle L')).toBeInTheDocument();
    // Product 104 (Antiparras) is PAUSED — the catalog only lists ACTIVE.
    expect(screen.queryByText('Antiparras de alta gama')).not.toBeInTheDocument();
    expect(screen.queryByRole('navigation', { name: 'Paginación' })).not.toBeInTheDocument();
  });

  it('reproduces the exact view when mounted with a fully-populated query string', async () => {
    renderPage(
      '/products?search=skis&category=jacket&size.jacket=m&gender=women&condition=good' +
        '&currency=usd&minPrice.usd=10&maxPrice.usd=50&minRating=4&orderBy=rating&direction=desc&page=1',
    );

    await screen.findByLabelText('Buscar equipo de ski, snowboard...');

    expect(screen.getByLabelText('Buscar equipo de ski, snowboard...')).toHaveValue('skis');
    expect(screen.getByLabelText('Campera')).toBeChecked();
    expect(screen.getByLabelText('M')).toBeChecked();
    expect(screen.getByLabelText('Mujeres')).toBeChecked();
    expect(screen.getByLabelText('Bueno')).toBeChecked();
    expect(screen.getByLabelText('USD $')).toBeChecked();
    expect(screen.getByLabelText('Mín USD $')).toHaveValue(10);
    expect(screen.getByLabelText('Máx USD $')).toHaveValue(50);
    expect(screen.getByRole('button', { name: '4 o más' })).toHaveAttribute('aria-pressed', 'true');
    expect(screen.getByLabelText('Ordenar por')).toHaveValue('rating-desc');
  });

  it('changing a category filter resets page to 1 while preserving search and the rest of the URL', async () => {
    renderPage('/products?search=skis&page=5');
    await screen.findByText('Campera de esquí premium');

    fireEvent.click(screen.getByLabelText('Esquís'));

    await waitFor(() => {
      const search = currentSearch();
      expect(search).toContain('category=skis');
      expect(search).toContain('search=skis');
      expect(search).toContain('page=1');
    });
  });

  it('unchecking a category clears its nested size.<slug> params instead of leaving orphans in the URL', async () => {
    // The mock `GET /products` filters by exact `category` string match against the fixture's
    // `category` field (which — a known fixture/domain mismatch, see `api/queries/catalog.ts`
    // — isn't a real `Category` slug), so this combination legitimately returns zero products.
    // Wait on the filter checkbox itself (always rendered) instead of a product card.
    renderPage('/products?category=jacket&size.jacket=m');
    await screen.findByLabelText('Campera');

    expect(screen.getByLabelText('Campera')).toBeChecked();
    expect(screen.getByLabelText('M')).toBeChecked();

    fireEvent.click(screen.getByLabelText('Campera'));

    await waitFor(() => {
      const search = currentSearch();
      expect(search).not.toContain('category=jacket');
      expect(search).not.toContain('size.jacket');
    });
  });

  it('unchecking a currency clears its price-range bounds instead of leaving orphans in the URL', async () => {
    renderPage('/products?currency=usd&minPrice.usd=10&maxPrice.usd=50');
    await screen.findByText('Campera de esquí premium');

    fireEvent.click(screen.getByLabelText('USD $'));

    await waitFor(() => {
      const search = currentSearch();
      expect(search).not.toContain('currency=usd');
      expect(search).not.toContain('minPrice.usd');
      expect(search).not.toContain('maxPrice.usd');
    });
  });

  it('clicking the already-active rating value clears minRating instead of reaffirming it', async () => {
    renderPage('/products?minRating=4');
    await screen.findByText('Campera de esquí premium');

    fireEvent.click(screen.getByRole('button', { name: '4 o más' }));

    await waitFor(() => expect(currentSearch()).not.toContain('minRating'));
  });

  it('offers the TOTAL_PRICE sort option only while a date range is active, never PRICE at the same time', async () => {
    renderPage('/products?dateFrom=2026-08-01&dateTo=2026-08-05');
    await screen.findByText('Campera de esquí premium');

    const select = screen.getByLabelText('Ordenar por') as HTMLSelectElement;
    const values = Array.from(select.options).map((o) => o.value);
    expect(values).toContain('total-price-asc');
    expect(values).not.toContain('price-asc');
  });

  it('offers the PRICE sort option, never TOTAL_PRICE, without an active date range', async () => {
    renderPage();
    await screen.findByText('Campera de esquí premium');

    const select = screen.getByLabelText('Ordenar por') as HTMLSelectElement;
    const values = Array.from(select.options).map((o) => o.value);
    expect(values).toContain('price-asc');
    expect(values).not.toContain('total-price-asc');
  });

  it('changing the sort dropdown updates orderBy/direction WITHOUT resetting the page', async () => {
    renderPage('/products?page=1');
    await screen.findByText('Campera de esquí premium');

    fireEvent.change(screen.getByLabelText('Ordenar por'), { target: { value: 'rating-desc' } });

    await waitFor(() => {
      const search = currentSearch();
      expect(search).toContain('orderBy=rating');
      expect(search).toContain('direction=desc');
      expect(search).toContain('page=1');
    });
  });

  it('shows the empty state when the backend returns no matches', async () => {
    server.use(
      http.get('*/api/products', ({ request }) =>
        HttpResponse.json([], { status: 200, headers: paginationHeaders(request.url, 1, 1, 0) }),
      ),
    );
    renderPage('/products?search=nonexistent-gear');

    await screen.findByText('Aún no hay resultados.');
    expect(screen.getByText('Probá con otros filtros o sé la primera persona en publicar un producto.')).toBeInTheDocument();
  });

  it('paginates via the Link header and preserves active filters when navigating to the next page', async () => {
    const manyProducts: ProductDto[] = Array.from({ length: 12 }, (_, i) => ({
      ...products[0],
      id: 900 + i,
      title: `Producto de catálogo ${i + 1}`,
      category: 'EQUIPMENT',
    }));
    server.use(
      http.get('*/api/products', ({ request }) => {
        const url = new URL(request.url);
        const page = Number(url.searchParams.get('page') ?? '1');
        const pageSize = 5;
        const totalPages = Math.ceil(manyProducts.length / pageSize);
        const start = (page - 1) * pageSize;
        const content = manyProducts.slice(start, start + pageSize);
        return HttpResponse.json(content, {
          status: 200,
          headers: paginationHeaders(request.url, page, totalPages, manyProducts.length),
        });
      }),
    );

    renderPage('/products?category=skis');
    await screen.findByText('Producto de catálogo 1');

    fireEvent.click(screen.getByRole('link', { name: 'Página siguiente' }));

    await screen.findByText('Producto de catálogo 6');
    await waitFor(() => {
      const search = currentSearch();
      expect(search).toContain('page=2');
      expect(search).toContain('category=skis');
    });
  });

  it('renders an ErrorPage when the products request fails', async () => {
    server.use(
      http.get('*/api/products', () => HttpResponse.json([{ errorMessage: 'boom' }], { status: 500 })),
    );
    renderPage();

    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '500');
  });
});
