// HistoryPage.test.tsx — S-F1.12 done-test (`05 §S-F1.12`).
//
// `GET /users/:id/history` isn't in the shared `handlers.ts` registry yet (same situation
// as `/api/users/:id/pickup-spots` in `ProfilePage.test.tsx`) — each test defines its own
// handler via `server.use(...)`, reusing `paginationHeaders` (from fixtures.ts) to build a
// realistic `Link`/`X-Total-Count` response, same shape the real paginated endpoint returns.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { productHandlers, locationHandlers, resetMockData } from '../../test/msw/handlers';
import { paginationHeaders } from '../../test/msw/fixtures';
import * as tokenStore from '../../auth/tokenStore';
import { HistoryPage } from './HistoryPage';

const USER_ID = 1;

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPage(initialPath = '/history') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route
            path="/history"
            element={
              <>
                <LocationProbe />
                <HistoryPage />
              </>
            }
          />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

/** JWT de prueba (`header.payload.signature`, sin firma real) — mismo patrón que `ProfilePage.test.tsx`. */
function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
}

function loginAsSelf(): void {
  tokenStore.setAccess(makeToken({ sub: 'renter@example.com', uid: USER_ID, roles: ['ROLE_USER'] }));
}

interface HistoryEntryFixture {
  lastViewedAt: string;
  _links: { self: { href: string }; product: { href: string } };
}

function historyEntry(productId: number, lastViewedAt: string): HistoryEntryFixture {
  return {
    lastViewedAt,
    _links: {
      self: { href: `/api/users/${USER_ID}/history/${productId}` },
      product: { href: `/api/products/${productId}` },
    },
  };
}

/** Same shape as the real paginated endpoint: `Link` + `X-Total-Count`, page-sliced. */
function historyHandler(entries: HistoryEntryFixture[], pageSize = 10) {
  return http.get('*/api/users/:id/history', ({ request }) => {
    const url = new URL(request.url);
    const rawPage = url.searchParams.get('page');
    const page = rawPage ? Number.parseInt(rawPage, 10) || 1 : 1;
    const totalCount = entries.length;
    const totalPages = Math.max(1, Math.ceil(totalCount / pageSize));
    const currentPage = Math.min(Math.max(page, 1), totalPages);
    const start = (currentPage - 1) * pageSize;
    const content = entries.slice(start, start + pageSize);
    return HttpResponse.json(content, {
      status: 200,
      headers: paginationHeaders(request.url, currentPage, totalPages, totalCount),
    });
  });
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  loginAsSelf();
  server.use(...productHandlers, ...locationHandlers);
});

afterEach(() => {
  cleanup();
  localStorage.clear();
  sessionStorage.clear();
});

describe('HistoryPage', () => {
  it('resolves each entry to its full product (in parallel) and shows the last-viewed date and the effective-today price', async () => {
    server.use(historyHandler([historyEntry(101, '2026-07-20T15:42:00')]));

    renderPage();

    await screen.findByText('Campera de esquí premium');
    expect(screen.getByText('Bariloche')).toBeInTheDocument();
    // effectivePrice of product 101 in the seed is 25 USD, not any "at the time of the visit" field.
    expect(screen.getByText('US$25')).toBeInTheDocument();
    expect(screen.getByText(/Visto por última vez:\s*20\/07\/2026 15:42/)).toBeInTheDocument();
  });

  it('a product visited more than once appears only once in the rendered list (dedup by product id, no duplicate key)', async () => {
    server.use(
      historyHandler([
        historyEntry(101, '2026-07-20T15:42:00'),
        historyEntry(101, '2026-07-18T09:00:00'),
        historyEntry(103, '2026-07-19T12:00:00'),
      ]),
    );

    renderPage();

    await screen.findByText('Campera de esquí premium');
    expect(screen.getAllByText('Campera de esquí premium')).toHaveLength(1);
    expect(screen.getByText('Set de esquís all-mountain')).toBeInTheDocument();
  });

  it('shows an empty state with a CTA to /products when there is no history', async () => {
    server.use(historyHandler([]));

    renderPage();

    await screen.findByText('Sin historial');
    expect(screen.getByText('Todavía no viste ningún producto.')).toBeInTheDocument();
    const cta = screen.getByRole('link', { name: 'Explorar catálogo' });
    expect(cta).toHaveAttribute('href', '/products');
  });

  it('keeps the page number in the URL (survives what would be a refresh)', async () => {
    server.use(historyHandler([historyEntry(101, '2026-07-20T15:42:00')]));

    renderPage('/history?page=1');
    await screen.findByText('Campera de esquí premium');

    expect(screen.getByTestId('location-search').textContent).toBe('?page=1');
  });

  it('paginates via the Link header: page 2 shows the remaining product and preserves the query param', async () => {
    server.use(
      historyHandler(
        [historyEntry(101, '2026-07-20T15:42:00'), historyEntry(103, '2026-07-10T08:00:00')],
        1,
      ),
    );

    renderPage('/history?page=1');
    await screen.findByText('Campera de esquí premium');
    expect(screen.queryByText('Set de esquís all-mountain')).not.toBeInTheDocument();

    const next = screen.getByRole('link', { name: 'Página siguiente' });
    fireEvent.click(next);

    await waitFor(() => {
      expect(screen.getByTestId('location-search').textContent).toBe('?page=2');
    });
    await screen.findByText('Set de esquís all-mountain');
  });
});
