// MyReportsPage.test.tsx — S-F3.8 done-test (`05 §S-F3.8`).
//
// `GET /reports?awaitingProviderResponse=true` isn't filtered by the shared handler in
// `handlers.ts` (it only understands `product`/`status`) — same situation as
// `GET /users/:id/history` in `HistoryPage.test.tsx`: each test defines its own `/api/reports`
// handler via `server.use(...)`, reusing `paginationHeaders` (from fixtures.ts) to build a
// realistic `Link`/`X-Total-Count` response. `/api/products/:id` reuses the shared
// `productHandlers` (real seed titles); `/api/reports/:id/conversation` is overridden per test
// so the admin's question text is deterministic.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { productHandlers, resetMockData } from '../../test/msw/handlers';
import { paginationHeaders } from '../../test/msw/fixtures';
import { MyReportsPage } from './MyReportsPage';

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPage(initialPath = '/my-listings/reports') {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route
            path="/my-listings/reports"
            element={
              <>
                <LocationProbe />
                <MyReportsPage />
              </>
            }
          />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

interface ReportFixture {
  id: number;
  productId: number;
  createdAt: string;
}

function reportRow(fixture: ReportFixture) {
  return {
    id: fixture.id,
    status: 'PENDING' as const,
    createdAt: fixture.createdAt,
    _links: {
      self: { href: `/api/reports/${fixture.id}` },
      product: { href: `/api/products/${fixture.productId}` },
      conversation: { href: `/api/reports/${fixture.id}/conversation` },
    },
  };
}

/** Same shape as the real paginated endpoint: `Link` + `X-Total-Count`, page-sliced. */
function reportsAwaitingHandler(fixtures: ReportFixture[], pageSize = 10) {
  return http.get('*/api/reports', ({ request }) => {
    const url = new URL(request.url);
    const rawPage = url.searchParams.get('page');
    const page = rawPage ? Number.parseInt(rawPage, 10) || 1 : 1;
    const totalCount = fixtures.length;
    const totalPages = Math.max(1, Math.ceil(totalCount / pageSize));
    const currentPage = Math.min(Math.max(page, 1), totalPages);
    const start = (currentPage - 1) * pageSize;
    const content = fixtures.slice(start, start + pageSize).map(reportRow);
    return HttpResponse.json(content, {
      status: 200,
      headers: paginationHeaders(request.url, currentPage, totalPages, totalCount),
    });
  });
}

function conversationHandler(byReportId: Record<number, { text: string; createdAt: string }>) {
  return http.get('*/api/reports/:id/conversation', ({ params }) => {
    const id = Number(params.id);
    const question = byReportId[id];
    const messages = question
      ? [
          {
            author: 'ADMIN' as const,
            text: question.text,
            createdAt: question.createdAt,
            _links: { report: { href: `/api/reports/${id}` } },
          },
        ]
      : [];
    return HttpResponse.json(messages, { status: 200, headers: { 'X-Total-Count': String(messages.length) } });
  });
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  server.use(...productHandlers);
});

afterEach(() => {
  cleanup();
});

describe('MyReportsPage', () => {
  it('shows the empty state when there are no reports awaiting a provider response', async () => {
    server.use(reportsAwaitingHandler([]), conversationHandler({}));

    renderPage();

    await screen.findByText('No tenés solicitudes pendientes');
    expect(screen.getByText('Cuando un administrador necesite que aclares algo, vas a verlo acá.')).toBeInTheDocument();
  });

  it('paginates via the Link header and preserves the base route with no extra filter params', async () => {
    server.use(
      reportsAwaitingHandler(
        [
          { id: 501, productId: 101, createdAt: '2026-07-20T10:00:00' },
          { id: 502, productId: 103, createdAt: '2026-07-18T09:00:00' },
        ],
        1,
      ),
      conversationHandler({
        501: { text: '¿Podés confirmar el estado real del producto?', createdAt: '2026-07-20T10:05:00' },
        502: { text: '¿La publicación sigue vigente?', createdAt: '2026-07-18T09:10:00' },
      }),
    );

    renderPage('/my-listings/reports?page=1');
    await screen.findByText('Campera de esquí premium');
    expect(screen.getByText('¿Podés confirmar el estado real del producto?')).toBeInTheDocument();
    expect(screen.queryByText('Set de esquís all-mountain')).not.toBeInTheDocument();

    const next = screen.getByRole('link', { name: 'Página siguiente' });
    fireEvent.click(next);

    await waitFor(() => {
      expect(screen.getByTestId('location-search').textContent).toBe('?page=2');
    });
    await screen.findByText('Set de esquís all-mountain');
    expect(screen.getByText('¿La publicación sigue vigente?')).toBeInTheDocument();
  });
});
