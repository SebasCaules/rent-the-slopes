// AdminReportsPage.test.tsx — S-F3.2 done-test (`05 §S-F3.2`).
//
// `setLanguage('es')` fuerza el idioma: sin esto el idioma inicial depende de
// `navigator.language` (jsdom -> `en-US`), lo que haría el test dependiente del entorno
// (mismo patrón que `AdminUsersPage.test.tsx`).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { productHandlers, reportHandlers, resetMockData, userHandlers } from '../../test/msw/handlers';
import { AdminReportsPage } from './AdminReportsPage';

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPage(initialPath = '/admin/reports') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route
            path="/admin/reports"
            element={
              <>
                <LocationProbe />
                <AdminReportsPage />
              </>
            }
          />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  server.use(...userHandlers, ...productHandlers, ...reportHandlers);
});

afterEach(() => {
  cleanup();
});

describe('AdminReportsPage', () => {
  it('renders the report rows with resolved product title and reporter email', async () => {
    renderPage();

    await screen.findByText('Antiparras de alta gama');
    expect(screen.getByText('Campera de esquí premium')).toBeInTheDocument();
    expect(screen.getByText('Botas de esquí talle 42')).toBeInTheDocument();
    expect(screen.getAllByText('renter@example.com').length).toBeGreaterThan(0);
  });

  it('shows the exact-date chip variant when from === to', async () => {
    renderPage('/admin/reports?from=2026-06-20&to=2026-06-20');

    await screen.findByText('Fecha: 20/06/2026');
  });

  it('shows the range-date chip variant when from and to differ', async () => {
    renderPage('/admin/reports?from=2026-05-30&to=2026-07-01');

    await screen.findByText('30/05/2026 – 01/07/2026');
  });

  it('shows the from-only chip variant', async () => {
    renderPage('/admin/reports?from=2026-06-20');

    await screen.findByText('Desde: 20/06/2026');
  });

  it('shows the until-only chip variant', async () => {
    renderPage('/admin/reports?to=2026-06-20');

    await screen.findByText('Hasta: 20/06/2026');
  });

  it('changing a filter and applying resets the page to 1 while preserving the other applied filters', async () => {
    renderPage('/admin/reports?status=PENDING&page=3');
    await screen.findByText('Antiparras de alta gama');

    fireEvent.change(screen.getByLabelText('Motivo'), { target: { value: 'SPAM_DUPLICATE' } });
    fireEvent.click(screen.getByRole('button', { name: 'Aplicar' }));

    await waitFor(() => {
      const search = new URLSearchParams(screen.getByTestId('location-search').textContent ?? '');
      expect(search.get('status')).toBe('PENDING');
      expect(search.get('reason')).toBe('SPAM_DUPLICATE');
      expect(search.get('page')).toBe('1');
    });
  });

  it('renders the unfiltered empty state when there are no reports at all', async () => {
    server.use(
      http.get('*/api/reports', () =>
        HttpResponse.json([], { status: 200, headers: { 'X-Total-Count': '0' } }),
      ),
    );
    renderPage();

    await screen.findByText('Sin reportes en el sistema');
    expect(screen.queryByText('Limpiar filtros')).not.toBeInTheDocument();
  });

  it('renders the filtered empty state (with clear-filters CTA) when filters match nothing', async () => {
    renderPage('/admin/reports?reason=OTHER');

    await screen.findByText('Ningún reporte coincide con los filtros');
    expect(screen.getByText('Limpiar filtros')).toBeInTheDocument();
  });

  it('removing a filter chip only stages the change — the list keeps the applied filter until Aplicar', async () => {
    renderPage('/admin/reports?status=PENDING');
    await screen.findByText('Antiparras de alta gama');

    const chipRemove = screen.getByRole('button', { name: /Quitar filtro Estado: Pendiente/ });
    fireEvent.click(chipRemove);

    // Still staged, not applied — the pending-changes hint shows and the URL (= the applied
    // filter, what the data query keys on) is untouched.
    expect(await screen.findByText('Cambios sin aplicar — tocá Aplicar')).toBeInTheDocument();
    expect(screen.getByTestId('location-search').textContent).toBe('?status=PENDING');
  });
});
