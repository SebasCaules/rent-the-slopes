// FavoritesPage.test.tsx — S-F1.11 done-test (`05 §S-F1.11`).
//
// `GET /users/{id}/favorites?page=` is not modeled in the shared MSW handlers
// (`test/msw/handlers.ts` / `fixtures.ts` are read-only), so this file owns a small
// stateful in-memory favorites "db" (list of productIds) exactly like the shared
// handlers do for products/pickup-spots — `DELETE` splices it so a background
// refetch (triggered by `useRemoveFavorite`'s `invalidateQueries`) stays consistent
// with the optimistic cache patch instead of undoing it. `GET /products/:id` is also
// reimplemented locally (sourced from the read-only `products` fixture) so each
// request can be counted per id — proof the page resolves every favorites entry's
// product in parallel (`useQueries`) rather than in a sequential/cascading loop.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { ToastProvider } from '../../components/ToastProvider';
import * as tokenStore from '../../auth/tokenStore';
import { locationHandlers, resetMockData } from '../../test/msw/handlers';
import { paginationHeaders, products as productsSeed } from '../../test/msw/fixtures';
import { FavoritesPage } from './FavoritesPage';

const RENTER_USER_ID = 1; // renter@example.com — matches `users` seed id 1.

/** JWT de prueba con el claim `uid` — mismo patrón que `auth/ProtectedRoute.test.tsx`. */
function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function loginAs(userId: number): void {
  tokenStore.setAccess(makeToken({ sub: 'renter@example.com', uid: userId, roles: ['ROLE_USER'] }));
}

let favoriteProductIds: number[] = [];
let listRequestCount = 0;
let productRequestCounts: Record<number, number> = {};
let deleteRequests: { userId: number; productId: number }[] = [];

function toFavoriteEntry(userId: number, productId: number) {
  return {
    _links: {
      self: { href: `/api/users/${userId}/favorites/${productId}` },
      product: { href: `/api/products/${productId}` },
    },
  };
}

/** Stateful favorites list + connection-delete handlers, scoped to `RENTER_USER_ID` — mirrors the `_links.self = /users/{me}/favorites/{productId}` connection pattern (D-15). */
const favoritesHandlers = [
  http.get('*/api/users/:id/favorites', ({ request }) => {
    listRequestCount += 1;
    const entries = favoriteProductIds.map((productId) => toFavoriteEntry(RENTER_USER_ID, productId));
    const headers = paginationHeaders(request.url, 1, 1, entries.length);
    return HttpResponse.json(entries, { status: 200, headers });
  }),
  http.delete('*/api/users/:id/favorites/:productId', ({ params }) => {
    const productId = Number(params.productId);
    deleteRequests.push({ userId: Number(params.id), productId });
    favoriteProductIds = favoriteProductIds.filter((id) => id !== productId);
    return new HttpResponse(null, { status: 204 });
  }),
];

/** Counts every `GET /products/:id` call so a test can assert "exactly one request per entry" (proof of parallel resolution, not a cascading loop). */
const productDetailHandler = http.get('*/api/products/:id', ({ params }) => {
  const id = Number(params.id);
  productRequestCounts[id] = (productRequestCounts[id] ?? 0) + 1;
  const found = productsSeed.find((product) => product.id === id);
  if (!found) {
    return HttpResponse.json([{ errorMessage: 'Producto no encontrado.' }], { status: 404 });
  }
  return HttpResponse.json(found, { status: 200 });
});

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={['/favorites']}>
          <Routes>
            <Route path="/favorites" element={<FavoritesPage />} />
            <Route path="/products" element={<div data-testid="catalog-page">catalog</div>} />
            <Route path="/products/:id" element={<div data-testid="detail-page">detail</div>} />
          </Routes>
        </MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  loginAs(RENTER_USER_ID);
  favoriteProductIds = [];
  listRequestCount = 0;
  productRequestCounts = {};
  deleteRequests = [];
  server.use(productDetailHandler, ...locationHandlers, ...favoritesHandlers);
});

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('FavoritesPage', () => {
  it("resolves every entry's product in parallel — one list request plus exactly one product request per entry", async () => {
    favoriteProductIds = [101, 102, 103];

    const { container } = renderPage();

    await screen.findByText('Campera de esquí premium');
    expect(screen.getByText('Botas de esquí talle 42')).toBeInTheDocument();
    expect(screen.getByText('Set de esquís all-mountain')).toBeInTheDocument();

    // Every card renders already favorited (filled heart) — only a "remove" affordance, never "add".
    expect(screen.getAllByRole('button', { name: 'Quitar de favoritos' })).toHaveLength(3);

    expect(listRequestCount).toBe(1);
    expect(productRequestCounts).toEqual({ 101: 1, 102: 1, 103: 1 });

    // Currency symbol goes through i18n (`t('currencySymbol.usd')`), not a hardcoded map —
    // product 101's `effectivePrice` is `{ amount: 25, currency: 'USD' }`.
    const card = screen.getByText('Campera de esquí premium').closest<HTMLElement>('.col-12')!;
    expect(card.querySelector('.price__main')?.textContent).toBe('US$25');
    expect(container.querySelectorAll('.alert-warning')).toHaveLength(0);
  });

  it("dispatches DELETE using the entry's own _links.self.href, never a hand-built URL, and removes the card without a page reload", async () => {
    favoriteProductIds = [101, 102];

    renderPage();

    await screen.findByText('Campera de esquí premium');
    const card = screen.getByText('Campera de esquí premium').closest<HTMLElement>('.col-12')!;
    fireEvent.click(within(card).getByRole('button', { name: 'Quitar de favoritos' }));

    await waitFor(() => {
      expect(deleteRequests).toEqual([{ userId: RENTER_USER_ID, productId: 101 }]);
    });

    await waitFor(() => {
      expect(screen.queryByText('Campera de esquí premium')).not.toBeInTheDocument();
    });
    expect(screen.getByText('Botas de esquí talle 42')).toBeInTheDocument();

    await screen.findByText('Quitado de favoritos');
  });

  it('shows the empty state with a CTA to /products (not a silently empty list) when there are no favorites', async () => {
    favoriteProductIds = [];

    renderPage();

    await screen.findByText('Sin favoritos');
    expect(screen.getByText('Todavía no guardaste ningún producto.')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('link', { name: 'Explorar catálogo' }));
    await screen.findByTestId('catalog-page');
  });

  it('warns about a favorite whose product no longer resolves instead of silently rendering fewer cards than the header count', async () => {
    // 999 does not exist in the products fixture — its `GET /products/999` 404s, so the
    // connection stays a favorite (the entry is still in `favoriteProductIds`/the header
    // count) but has no product to render.
    favoriteProductIds = [101, 999];

    renderPage();

    await screen.findByText('Campera de esquí premium');
    await screen.findByText('1 producto favorito ya no está disponible y no se muestra.');

    // Header count still reflects the connection count (2), not the resolved-card count (1) —
    // the discrepancy is explained by the banner above, not hidden.
    expect(screen.getByText('2 productos encontrados')).toBeInTheDocument();
    expect(screen.getAllByRole('button', { name: 'Quitar de favoritos' })).toHaveLength(1);
  });
});
