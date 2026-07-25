// AdminProductsPage.test.tsx — S-F3.1 done-test (`05 §S-F3.1`).
//
// `setLanguage('es')` forces the locale for every test (jsdom defaults to `en-US`,
// same rationale as `AdminUsersPage.test.tsx`).
//
// The trigger button of `AdminProductStatusMenu` has NO `aria-label` (mirrors
// `admin/products.jsp`'s status pill: only a `title` attribute, same as the legacy
// markup) — its accessible name is the visible status text ("Activo", "Pausado", ...),
// not the `title`. Queries below select it by that visible text, scoped `within` the
// row to avoid clashing with another row that happens to share the same status.
//
// The delete confirm button's text ("Eliminar") is IDENTICAL to the dropdown item
// that opens it — both stay mounted in the DOM at the same time (only a CSS class
// toggles the dropdown's visibility, `admin-status-menu` items are never unmounted).
// Delete-confirmation clicks are therefore scoped to `screen.getByRole('dialog')`.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { paginationHeaders } from '../../test/msw/fixtures';
import { locationHandlers } from '../../test/msw/handlers';
import { ToastProvider } from '../../components/ToastProvider';
import { AdminProductsPage } from './AdminProductsPage';

interface MockProduct {
  id: number;
  title: string;
  category: string;
  location: string;
  status: string;
  providerId: number;
  imageIds: number[];
}

const ACTIVE_PRODUCT: MockProduct = {
  id: 201,
  title: 'Campera de prueba',
  category: 'JACKET',
  location: 'BARILOCHE',
  status: 'ACTIVE',
  providerId: 2,
  imageIds: [9101],
};
const PAUSED_PRODUCT: MockProduct = {
  id: 202,
  title: 'Bastones usados',
  category: 'SKI_POLES',
  location: 'BARILOCHE',
  status: 'PAUSED',
  providerId: 2,
  imageIds: [],
};
const UNDER_REVIEW_PRODUCT: MockProduct = {
  id: 203,
  title: 'Producto en revision',
  category: 'HELMET',
  location: 'USHUAIA',
  status: 'UNDER_REVIEW',
  providerId: 4,
  imageIds: [],
};
const DELETED_PRODUCT: MockProduct = {
  id: 204,
  title: 'Producto eliminado',
  category: 'GOGGLES',
  location: 'USHUAIA',
  status: 'DELETED',
  providerId: 4,
  imageIds: [],
};
// `Product.isPaused()` (`models/Product.java:168`) is `status == PAUSED` ONLY — this
// status is deliberately distinct (own row in the legacy JSP's `c:otherwise` branch,
// `admin/products.jsp:376`) and must offer Pause, never Resume.
const PAUSED_NO_PICKUP_PRODUCT: MockProduct = {
  id: 205,
  title: 'Snowboard sin punto de retiro',
  category: 'SNOWBOARD',
  location: 'BARILOCHE',
  status: 'PAUSED_NO_PICKUP_SPOT',
  providerId: 2,
  imageIds: [],
};

const BASE_PRODUCTS: MockProduct[] = [
  ACTIVE_PRODUCT,
  PAUSED_PRODUCT,
  UNDER_REVIEW_PRODUCT,
  DELETED_PRODUCT,
  PAUSED_NO_PICKUP_PRODUCT,
];

const USERS_BY_ID: Record<number, { id: number; name: string; surname: string; email: string }> = {
  2: { id: 2, name: 'Martín', surname: 'Olmedo', email: 'provider@example.com' },
  4: { id: 4, name: 'Sofía', surname: 'Lima', email: 'otherprovider@example.com' },
};

function toDto(p: MockProduct) {
  return {
    ...p,
    _links: {
      self: { href: `/api/products/${p.id}` },
      provider: { href: `/api/users/${p.providerId}` },
    },
  };
}

/** Mirrors the ADMIN-only filter semantics added to the base `GET /products` handler. */
function productsHandler(items: MockProduct[] = BASE_PRODUCTS) {
  return http.get('*/api/products', ({ request }) => {
    const url = new URL(request.url);
    let filtered = items;
    const status = url.searchParams.get('status');
    if (status) {
      filtered = filtered.filter((p) => p.status === status);
    }
    const category = url.searchParams.get('category');
    if (category) {
      filtered = filtered.filter((p) => p.category === category);
    }
    const titleQuery = url.searchParams.get('titleQuery');
    if (titleQuery) {
      const needle = titleQuery.toLowerCase();
      filtered = filtered.filter((p) => p.title.toLowerCase().includes(needle));
    }
    const providerQuery = url.searchParams.get('providerQuery');
    if (providerQuery) {
      const needle = providerQuery.toLowerCase();
      filtered = filtered.filter((p) => USERS_BY_ID[p.providerId]?.email.toLowerCase().includes(needle));
    }
    const headers = paginationHeaders(request.url, 1, 1, filtered.length);
    return HttpResponse.json(filtered.map(toDto), { status: 200, headers });
  });
}

function usersHandler() {
  return http.get('*/api/users/:id', ({ params }) => {
    const user = USERS_BY_ID[Number(params.id)];
    if (!user) {
      return HttpResponse.json([{ errorMessage: 'not found' }], { status: 404 });
    }
    return HttpResponse.json(user, { status: 200 });
  });
}

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-probe">{location.pathname}{location.search}</div>;
}

function renderPage(initialPath = '/admin/products') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <Routes>
            <Route
              path="/admin/products"
              element={
                <>
                  <LocationProbe />
                  <AdminProductsPage />
                </>
              }
            />
            <Route path="/products/:id" element={<div data-testid="product-detail-stub">stub-detail</div>} />
            <Route path="/admin/reports/by-product/:id" element={<div data-testid="reports-by-product-stub">stub-reports</div>} />
          </Routes>
        </MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  setLanguage('es');
  server.use(...locationHandlers, productsHandler(), usersHandler());
});

afterEach(() => {
  cleanup();
});

describe('AdminProductsPage', () => {
  it('renders the correct status-pill variant per product status (dropdown / link / static)', async () => {
    renderPage();
    await screen.findByText('Campera de prueba');

    // ACTIVE -> interactive dropdown trigger (accessible name = the visible status text).
    const activeRow = screen.getByText('Campera de prueba').closest('tr')!;
    expect(within(activeRow).getByRole('button', { name: 'Activo' })).toBeInTheDocument();

    // UNDER_REVIEW -> plain link to the product's report dashboard, no menu.
    const reviewRow = screen.getByText('Producto en revision').closest('tr')!;
    const reviewLink = within(reviewRow).getByRole('link', { name: /Bajo revisión/ });
    expect(reviewLink).toHaveAttribute('href', '/admin/reports/by-product/203');

    // DELETED -> static pill in the status cell — no button/link there (the row still has its
    // own "Ver producto" action link in the actions cell, so the check is scoped to the status
    // cell specifically, not the whole row).
    const deletedRow = screen.getByText('Producto eliminado').closest('tr')!;
    const deletedStatusCell = deletedRow.querySelector('.admin-table__cell-status') as HTMLElement;
    expect(within(deletedStatusCell).queryByRole('button')).not.toBeInTheDocument();
    expect(within(deletedStatusCell).queryByRole('link')).not.toBeInTheDocument();
    expect(within(deletedStatusCell).getByText('Eliminado')).toBeInTheDocument();

    // Provider column resolved in parallel via GET /users/{id}.
    expect(within(activeRow).getByText('provider@example.com')).toBeInTheDocument();
    expect(within(activeRow).queryByText('otherprovider@example.com')).not.toBeInTheDocument();
  });

  it('offers Pause (never Resume) for PAUSED_NO_PICKUP_SPOT, matching `Product.isPaused()` (only `PAUSED`)', async () => {
    renderPage();
    await screen.findByText('Snowboard sin punto de retiro');
    const row = screen.getByText('Snowboard sin punto de retiro').closest('tr')!;

    fireEvent.click(within(row).getByRole('button', { name: 'Pausado (sin punto de retiro)' }));

    expect(within(row).getByRole('button', { name: 'Pausar' })).toBeInTheDocument();
    expect(within(row).queryByRole('button', { name: 'Reanudar' })).not.toBeInTheDocument();
  });

  it('pauses a product only after confirming the modal, never on the first click', async () => {
    let patchBody: unknown = null;
    server.use(
      http.patch('*/api/products/:id', async ({ request }) => {
        patchBody = await request.json();
        return HttpResponse.json({}, { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText('Campera de prueba');
    const row = screen.getByText('Campera de prueba').closest('tr')!;

    fireEvent.click(within(row).getByRole('button', { name: 'Activo' }));
    fireEvent.click(within(row).getByRole('button', { name: 'Pausar' }));

    expect(patchBody).toBeNull();

    await screen.findByText('¿Pausar publicación?');
    const dialog = screen.getByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Sí, pausar' }));

    await waitFor(() => expect(patchBody).toEqual({ status: 'PAUSED' }));
  });

  it('resumes a paused product directly (no confirm modal), same as the legacy JSP', async () => {
    let patchBody: unknown = null;
    server.use(
      http.patch('*/api/products/:id', async ({ request }) => {
        patchBody = await request.json();
        return HttpResponse.json({}, { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText('Bastones usados');
    const row = screen.getByText('Bastones usados').closest('tr')!;

    fireEvent.click(within(row).getByRole('button', { name: 'Pausado' }));
    fireEvent.click(within(row).getByRole('button', { name: 'Reanudar' }));

    await waitFor(() => expect(patchBody).toEqual({ status: 'ACTIVE' }));
  });

  it('deletes a product only after confirming the modal, removing the row without a full refetch', async () => {
    let deleteCalled = false;
    server.use(
      http.delete('*/api/products/:id', () => {
        deleteCalled = true;
        return new HttpResponse(null, { status: 204 });
      }),
    );

    renderPage();
    await screen.findByText('Bastones usados');
    const row = screen.getByText('Bastones usados').closest('tr')!;

    fireEvent.click(within(row).getByRole('button', { name: 'Pausado' }));
    fireEvent.click(within(row).getByRole('button', { name: 'Eliminar' }));

    expect(deleteCalled).toBe(false);

    await screen.findByText('¿Eliminar publicación?');
    const dialog = screen.getByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Eliminar' }));

    await waitFor(() => expect(deleteCalled).toBe(true));
    await waitFor(() => expect(screen.queryByText('Bastones usados')).not.toBeInTheDocument());
    // The other rows are untouched.
    expect(screen.getByText('Campera de prueba')).toBeInTheDocument();
  });

  it('shows an error toast (instead of failing silently) when the status mutation is rejected', async () => {
    server.use(
      http.patch('*/api/products/:id', () =>
        HttpResponse.json([{ errorMessage: 'El proveedor no tiene puntos de retiro activos.' }], { status: 409 }),
      ),
    );

    renderPage();
    await screen.findByText('Bastones usados');
    const row = screen.getByText('Bastones usados').closest('tr')!;

    fireEvent.click(within(row).getByRole('button', { name: 'Pausado' }));
    fireEvent.click(within(row).getByRole('button', { name: 'Reanudar' }));

    await screen.findByText('El proveedor no tiene puntos de retiro activos.');
  });

  it('clicking the status cell does not navigate to the product detail route', async () => {
    renderPage();
    await screen.findByText('Campera de prueba');
    const row = screen.getByText('Campera de prueba').closest('tr')!;

    fireEvent.click(within(row).getByRole('button', { name: 'Activo' }));

    expect(screen.queryByTestId('product-detail-stub')).not.toBeInTheDocument();
    expect(screen.getByTestId('location-probe').textContent).toContain('/admin/products');
  });

  it('clicking the title cell navigates to the product detail route', async () => {
    renderPage();
    await screen.findByText('Campera de prueba');
    const row = screen.getByText('Campera de prueba').closest('tr')!;

    fireEvent.click(within(row).getByText('Campera de prueba'));

    await screen.findByTestId('product-detail-stub');
  });

  it('applying a filter resets the page to 1 while preserving a previously applied filter', async () => {
    renderPage('/admin/products?page=3');
    await screen.findByText('Campera de prueba');

    fireEvent.change(screen.getByLabelText('Estado'), { target: { value: 'PAUSED' } });
    fireEvent.click(screen.getByRole('button', { name: 'Aplicar' }));

    await waitFor(() => {
      const search = screen.getByTestId('location-probe').textContent ?? '';
      expect(search).toContain('status=PAUSED');
      expect(search).toContain('page=1');
    });

    await screen.findByText('Bastones usados');

    fireEvent.change(screen.getByLabelText('Categoría'), { target: { value: 'SKI_POLES' } });
    fireEvent.click(screen.getByRole('button', { name: 'Aplicar' }));

    await waitFor(() => {
      const search = screen.getByTestId('location-probe').textContent ?? '';
      expect(search).toContain('status=PAUSED');
      expect(search).toContain('category=SKI_POLES');
      expect(search).toContain('page=1');
    });
  });

  it('removing an active filter chip only stages the change until Aplicar is clicked', async () => {
    renderPage('/admin/products?status=PAUSED');
    await screen.findByText('Bastones usados');

    expect(screen.getByText('1 filtro activo')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Quitar filtro/ }));

    // Staged only — the applied filter (and therefore the fetched data) hasn't changed yet.
    expect(screen.getByText('Cambios sin aplicar — tocá Aplicar')).toBeInTheDocument();
    expect(screen.getByText('Bastones usados')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Aplicar' }));

    await waitFor(() => {
      const search = screen.getByTestId('location-probe').textContent ?? '';
      expect(search).not.toContain('status=');
    });
  });

  it('shows the unfiltered empty state when there are no products at all', async () => {
    server.use(productsHandler([]));
    renderPage();

    await screen.findByText('Aún no hay productos publicados');
  });

  it('shows the filtered empty state (with a clear CTA) when filters exclude every product', async () => {
    renderPage('/admin/products?providerQuery=nadie-existe@example.com');

    await screen.findByText('Sin productos para esos filtros');
    expect(screen.getByRole('link', { name: 'Limpiar filtros' })).toBeInTheDocument();
  });
});
