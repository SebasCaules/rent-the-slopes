// MyListingsPage.test.tsx — S-F1.5 done-test (`05 §S-F1.5`).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { productHandlers, resetMockData } from '../../test/msw/handlers';
import { products as productsSeed } from '../../test/msw/fixtures';
import type { ProductDto } from '../../test/msw/fixtures';
import { ToastProvider } from '../../components/ToastProvider';
import { MyListingsPage } from './MyListingsPage';

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPage(initialPath = '/my-listings') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <Routes>
            <Route
              path="/my-listings"
              element={
                <>
                  <LocationProbe />
                  <MyListingsPage />
                </>
              }
            />
          </Routes>
        </MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

/** Default override: no reports awaiting a provider response — most tests don't care about that banner. */
const NO_REPORTS_AWAITING = http.get('*/api/reports', () =>
  HttpResponse.json([], { status: 200, headers: { 'X-Total-Count': '0' } }),
);

function reportsAwaitingHandler(count: number) {
  return http.get('*/api/reports', () =>
    HttpResponse.json([], { status: 200, headers: { 'X-Total-Count': String(count) } }),
  );
}

/** `owner=self` resolves to provider@example.com (id 2) in the base handler — every seed product
 * already belongs to that provider, so the override below only needs to tweak `stale`/`status`. */
function productsHandler(items: ProductDto[]) {
  return http.get('*/api/products', () => HttpResponse.json(items, { status: 200, headers: { 'X-Total-Count': String(items.length) } }));
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  server.use(...productHandlers, NO_REPORTS_AWAITING);
});

afterEach(() => {
  cleanup();
});

describe('MyListingsPage', () => {
  it('lists the owner products, including a paused one, with no stale/reports banners by default', async () => {
    renderPage();
    await screen.findByText('Campera de esquí premium');

    expect(screen.getByText('Antiparras de alta gama')).toBeInTheDocument(); // PAUSED product (id 104)
    expect(screen.queryByText(/solicitud\(es\) del administrador/)).not.toBeInTheDocument();
    expect(screen.queryByText(/sin reservas en los últimos 30 días/)).not.toBeInTheDocument();
  });

  it('cancelling the pause confirmation makes no request and the switch stays checked', async () => {
    let patchCount = 0;
    server.use(
      http.patch('*/api/products/:id', async ({ request }) => {
        patchCount += 1;
        await request.json();
        return HttpResponse.json({}, { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText('Campera de esquí premium');

    const card = screen.getByText('Campera de esquí premium').closest<HTMLElement>('.col-12')!;
    const toggle = within(card).getByRole('switch') as HTMLInputElement;
    expect(toggle.checked).toBe(true); // ACTIVE

    fireEvent.click(toggle);
    await screen.findByText('¿Pausar publicación?');

    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));
    await waitFor(() => {
      expect(screen.queryByText('¿Pausar publicación?')).not.toBeInTheDocument();
    });

    expect(patchCount).toBe(0);
    expect((within(card).getByRole('switch') as HTMLInputElement).checked).toBe(true);
  });

  it('confirming the pause dispatches a single PATCH with status=PAUSED', async () => {
    let patchCount = 0;
    let capturedBody: unknown = null;
    server.use(
      http.patch('*/api/products/:id', async ({ request }) => {
        patchCount += 1;
        capturedBody = await request.json();
        return HttpResponse.json({ ...productsSeed[0], status: 'PAUSED' }, { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText('Campera de esquí premium');

    const card = screen.getByText('Campera de esquí premium').closest<HTMLElement>('.col-12')!;
    fireEvent.click(within(card).getByRole('switch'));
    await screen.findByText('¿Pausar publicación?');

    fireEvent.click(screen.getByRole('button', { name: 'Sí, pausar' }));

    await waitFor(() => {
      expect(patchCount).toBe(1);
      expect(capturedBody).toEqual({ status: 'PAUSED' });
    });
  });

  it('confirming the activation dispatches a single PATCH with status=ACTIVE', async () => {
    let patchCount = 0;
    let capturedBody: unknown = null;
    server.use(
      http.patch('*/api/products/:id', async ({ request }) => {
        patchCount += 1;
        capturedBody = await request.json();
        return HttpResponse.json({ ...productsSeed[3], status: 'ACTIVE' }, { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText('Antiparras de alta gama'); // PAUSED product (id 104)

    const card = screen.getByText('Antiparras de alta gama').closest<HTMLElement>('.col-12')!;
    fireEvent.click(within(card).getByRole('switch'));
    await screen.findByText('¿Reactivar publicación?');

    fireEvent.click(screen.getByRole('button', { name: 'Sí, reactivar' }));

    await waitFor(() => {
      expect(patchCount).toBe(1);
      expect(capturedBody).toEqual({ status: 'ACTIVE' });
    });
  });

  it('confirming the delete dispatches a single DELETE and no PATCH', async () => {
    let deleteCount = 0;
    let patchCount = 0;
    server.use(
      http.delete('*/api/products/:id', () => {
        deleteCount += 1;
        return new HttpResponse(null, { status: 204 });
      }),
      http.patch('*/api/products/:id', () => {
        patchCount += 1;
        return HttpResponse.json({}, { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText('Campera de esquí premium');

    const card = screen.getByText('Campera de esquí premium').closest<HTMLElement>('.col-12')!;
    const dropdownToggle = card.querySelector('.product-card-status-pill');
    expect(dropdownToggle).not.toBeNull();
    fireEvent.click(dropdownToggle!);

    fireEvent.click(within(card).getByRole('button', { name: 'Eliminar' }));

    await screen.findByText('¿Eliminar publicación?');
    const dialog = screen.getByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Eliminar' }));

    await waitFor(() => {
      expect(deleteCount).toBe(1);
    });
    expect(patchCount).toBe(0);
  });

  it('renders no toggle for an UNDER_REVIEW product, only a locked label', async () => {
    const reviewed: ProductDto = { ...productsSeed[0], status: 'UNDER_REVIEW' };
    server.use(productsHandler([reviewed]));

    renderPage();
    await screen.findByText('Campera de esquí premium');

    const card = screen.getByText('Campera de esquí premium').closest<HTMLElement>('.col-12')!;
    expect(within(card).queryByRole('switch')).not.toBeInTheDocument();
    expect(within(card).getByText('Bajo revisión')).toBeInTheDocument();
  });

  it('renders the reports-awaiting and stale banners only when their counts are greater than 0', async () => {
    const staleProduct: ProductDto = { ...productsSeed[0], stale: true };
    server.use(reportsAwaitingHandler(2), productsHandler([staleProduct]));

    renderPage();
    await screen.findByText('Campera de esquí premium');

    expect(screen.getByText('Tenés 2 solicitud(es) del administrador')).toBeInTheDocument();
    expect(screen.getByText('Tenés 1 producto sin reservas en los últimos 30 días')).toBeInTheDocument();
  });

  it('keeps the page number in the URL (survives what would be a refresh)', async () => {
    renderPage('/my-listings?page=1');
    await screen.findByText('Campera de esquí premium');

    expect(screen.getByTestId('location-search').textContent).toBe('?page=1');
  });
});
