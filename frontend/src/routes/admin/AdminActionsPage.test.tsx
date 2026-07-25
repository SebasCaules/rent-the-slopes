// AdminActionsPage.test.tsx — S-F3.7 done-test (`05 §S-F3.7`).
//
// `setLanguage('es')` forces the language per test: without it the initial language depends on
// `navigator.language` (jsdom defaults to `en-US`), which would make the test env-dependent
// (same pattern as `AdminUsersPage.test.tsx`).
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { adminActionHandlers, resetMockData } from '../../test/msw/handlers';
import type { AdminActionDto } from '../../test/msw/fixtures';
import { AdminActionsPage } from './AdminActionsPage';

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPage(initialPath = '/admin/actions') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route
            path="/admin/actions"
            element={
              <>
                <LocationProbe />
                <AdminActionsPage />
              </>
            }
          />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

/** jsdom does no real layout — scrollHeight/clientHeight are always 0 unless stubbed (same helper as `ExpandableText.test.tsx`). */
function stubOverflow(scrollHeight: number, clientHeight: number) {
  vi.spyOn(Element.prototype, 'scrollHeight', 'get').mockReturnValue(scrollHeight);
  vi.spyOn(Element.prototype, 'clientHeight', 'get').mockReturnValue(clientHeight);
}

function actionFixture(overrides: Partial<AdminActionDto>): AdminActionDto {
  return {
    id: 1,
    adminUserId: 3,
    actionType: 'PRODUCT_PAUSED',
    targetType: 'PRODUCT',
    targetId: 104,
    reason: null,
    createdAt: '2026-06-22T10:00:00',
    _links: {
      self: { href: '/api/admin-actions/1' },
      admin: { href: '/api/users/3' },
      target: { href: '/api/products/104' },
    },
    ...overrides,
  };
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  server.use(...adminActionHandlers);
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

describe('AdminActionsPage', () => {
  it('renders the audit log rows: admin id, action label, target chip and formatted date', async () => {
    renderPage();
    // Waiting on the formatted date (rather than the action-type label) sidesteps the fact that
    // every action-type label is ALSO a static <option> in the actionType <Select> (present since
    // mount, independent of the data fetch) — findByText would otherwise resolve on that instead
    // of the fetched row.
    await screen.findByText('22/06/2026 10:00');

    const row = screen.getByText('22/06/2026 10:00').closest('tr')!;
    expect(within(row).getByText('Admin #3')).toBeInTheDocument();
    expect(within(row).getByText('Producto pausado')).toBeInTheDocument();
    expect(within(row).getByText('Producto #104')).toBeInTheDocument();
  });

  it('shows the reason "ver más" toggle only when the text actually overflows the 2-line clamp', async () => {
    // 1. Arrange
    stubOverflow(120, 40);
    server.use(
      http.get('*/api/admin-actions', () =>
        HttpResponse.json([actionFixture({ reason: 'A very long moderation reason that overflows two lines.' })], {
          status: 200,
          headers: { 'X-Total-Count': '1' },
        }),
      ),
    );

    // 2. Exercise
    renderPage();
    await screen.findByText('A very long moderation reason that overflows two lines.');

    // 3. Assert
    const toggle = document.querySelector('.admin-reason__toggle')!;
    expect(toggle).toHaveClass('is-visible');
  });

  it('hides the reason toggle when the text does not overflow', async () => {
    // 1. Arrange
    stubOverflow(40, 40);
    server.use(
      http.get('*/api/admin-actions', () =>
        HttpResponse.json([actionFixture({ reason: 'Short reason.' })], {
          status: 200,
          headers: { 'X-Total-Count': '1' },
        }),
      ),
    );

    // 2. Exercise
    renderPage();
    await screen.findByText('Short reason.');

    // 3. Assert
    const toggle = document.querySelector('.admin-reason__toggle')!;
    expect(toggle).not.toHaveClass('is-visible');
  });

  it('falls back to the em-dash when there is no reason and no auto-reason key for that action type', async () => {
    // 1. Arrange — REPORT_RESOLVED has no `reasonAuto.REPORT_RESOLVED` key defined
    server.use(
      http.get('*/api/admin-actions', () =>
        HttpResponse.json([actionFixture({ actionType: 'REPORT_RESOLVED', targetType: 'REPORT', targetId: 2, reason: null })], {
          status: 200,
          headers: { 'X-Total-Count': '1' },
        }),
      ),
    );

    // 2. Exercise
    renderPage();
    // Wait on the target chip (unique — unlike the action-type label, it is never also a static
    // <Select> option) so we know the fetched row actually rendered.
    await screen.findByText('Reporte #2');

    // 3. Assert
    const row = screen.getByText('Reporte #2').closest('tr')!;
    expect(within(row).getByText('—')).toBeInTheDocument();
  });

  it('falls back to the localized auto-reason text when the action type has one defined', async () => {
    // 1. Arrange — PRODUCT_REVIEW_STARTED has a `reasonAuto.PRODUCT_REVIEW_STARTED` key
    server.use(
      http.get('*/api/admin-actions', () =>
        HttpResponse.json([actionFixture({ actionType: 'PRODUCT_REVIEW_STARTED', reason: null })], {
          status: 200,
          headers: { 'X-Total-Count': '1' },
        }),
      ),
    );

    // 2. Exercise
    renderPage();
    // Same rationale as above: wait on the (unique) target chip, not the action-type label.
    await screen.findByText('Producto #104');

    // 3. Assert
    expect(screen.getByText('Pausa preventiva mientras se investiga el reporte')).toBeInTheDocument();
    expect(screen.queryByText('—')).not.toBeInTheDocument();
  });

  it('changing the actionType filter and applying resets page to 1, preserving actor/from/to', async () => {
    renderPage('/admin/actions?actor=3&from=2026-06-01&to=2026-06-30&page=2');
    await screen.findByText('Producto pausado');

    fireEvent.change(screen.getByLabelText('Tipo de acción'), { target: { value: 'PRODUCT_DELETED' } });
    fireEvent.click(screen.getByRole('button', { name: 'Aplicar' }));

    await waitFor(() => {
      const search = screen.getByTestId('location-search').textContent ?? '';
      expect(search).toContain('actionType=PRODUCT_DELETED');
      expect(search).toContain('actor=3');
      expect(search).toContain('from=2026-06-01');
      expect(search).toContain('to=2026-06-30');
      expect(search).toContain('page=1');
    });
  });

  it('shows the empty state (no CTA) when there are no actions and no filters applied', async () => {
    server.use(http.get('*/api/admin-actions', () => HttpResponse.json([], { status: 200, headers: { 'X-Total-Count': '0' } })));

    renderPage();

    await screen.findByText('Sin acciones de moderación registradas');
    expect(screen.queryByRole('link', { name: 'Limpiar filtros' })).not.toBeInTheDocument();
  });

  it('shows the filtered empty state with a "clear filters" CTA when filters are applied but nothing matches', async () => {
    server.use(http.get('*/api/admin-actions', () => HttpResponse.json([], { status: 200, headers: { 'X-Total-Count': '0' } })));

    renderPage('/admin/actions?actor=999');

    await screen.findByText('Sin resultados');
    expect(screen.getByRole('link', { name: 'Limpiar filtros' })).toBeInTheDocument();
  });
});
