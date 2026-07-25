// AdminReportsByProductPage.test.tsx — S-F3.4 done-test (`05 §S-F3.4`).
//
// Local MSW handlers only (this file does not import/extend `test/msw/handlers.ts` — the page's
// endpoints are entirely its own). `setLanguage('es')` pins the locale so assertions don't depend
// on `navigator.language` (jsdom defaults to `en-US`), same pattern as `AdminUsersPage.test.tsx`.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { ToastProvider } from '../../components/ToastProvider';
import { AdminReportsByProductPage } from './AdminReportsByProductPage';

const PRODUCT_ID = 42;
const PROVIDER_ID = 7;

function productFixture(overrides: Record<string, unknown> = {}) {
  return {
    id: PRODUCT_ID,
    title: 'Tabla de snowboard Burton',
    description: 'Una tabla de snowboard.',
    location: 'Bariloche',
    condition: 'GOOD',
    size: null,
    brand: 'Burton',
    gender: 'UNISEX',
    category: 'SNOWBOARD',
    paymentPreference: 'BOTH',
    status: 'ACTIVE',
    createdAt: '2025-12-01T10:00:00',
    providerId: PROVIDER_ID,
    defaultPrice: { id: 1, priceFrom: '2020-01-01', priceTo: null, amount: 100, currency: 'USD' },
    effectivePrice: { id: 1, priceFrom: '2020-01-01', priceTo: null, amount: 100, currency: 'USD' },
    imageIds: [501],
    pickupSpots: [],
    _links: {
      self: { href: `/api/products/${PRODUCT_ID}` },
      provider: { href: `/api/users/${PROVIDER_ID}` },
      images: { href: `/api/products/${PRODUCT_ID}/images` },
      quote: { href: `/api/products/${PRODUCT_ID}/quote` },
      availability: { href: `/api/products/${PRODUCT_ID}/availability` },
    },
    ...overrides,
  };
}

interface ReportFixtureOverrides {
  id: number;
  status?: 'PENDING' | 'RESOLVED' | 'REJECTED';
  reporterId?: number;
  conflictOfInterest?: boolean;
  comments?: string | null;
}

function reportFixture({ id, status = 'PENDING', reporterId, conflictOfInterest = false, comments = null }: ReportFixtureOverrides) {
  return {
    id,
    productId: PRODUCT_ID,
    reporterId,
    reason: 'INAPPROPRIATE_CONTENT',
    comments,
    status,
    resolution: status === 'RESOLVED' ? 'PRODUCT_PAUSED' : null,
    createdAt: '2026-01-02T09:15:00',
    resolvedAt: status === 'RESOLVED' ? '2026-01-03T09:15:00' : null,
    conflictOfInterest,
    _links: {
      self: { href: `/api/reports/${id}` },
      product: { href: `/api/products/${PRODUCT_ID}` },
      reporter: reporterId != null ? { href: `/api/users/${reporterId}` } : undefined,
      conversation: { href: `/api/reports/${id}/conversation` },
    },
  };
}

function userFixture(id: number, email: string) {
  return { id, email, _links: {} };
}

interface MockOptions {
  reports?: ReturnType<typeof reportFixture>[];
  summary?: { pending: number; resolved: number; rejected: number; firstAt?: string; lastAt?: string };
  product?: Record<string, unknown>;
  onPatch?: (id: string, body: unknown) => void;
}

function installHandlers({
  reports = [
    reportFixture({ id: 1, status: 'PENDING', reporterId: 101 }),
    reportFixture({ id: 2, status: 'PENDING', reporterId: 102 }),
    reportFixture({ id: 3, status: 'RESOLVED', reporterId: 103 }),
  ],
  summary = { pending: 2, resolved: 1, rejected: 0, firstAt: '2026-01-01T00:00:00', lastAt: '2026-01-02T09:15:00' },
  product = productFixture(),
  onPatch,
}: MockOptions = {}) {
  server.use(
    http.get('*/api/products/:id', () => HttpResponse.json(product)),
    http.get('*/api/reports', () =>
      HttpResponse.json(reports, {
        status: 200,
        headers: {
          'X-Total-Count': String(reports.length),
          'X-Rent-Slopes-Report-Pending': String(summary.pending),
          'X-Rent-Slopes-Report-Resolved': String(summary.resolved),
          'X-Rent-Slopes-Report-Rejected': String(summary.rejected),
          ...(summary.firstAt ? { 'X-Rent-Slopes-Report-First-At': summary.firstAt } : {}),
          ...(summary.lastAt ? { 'X-Rent-Slopes-Report-Last-At': summary.lastAt } : {}),
        },
      }),
    ),
    http.get('*/api/users/:id', ({ params }) => {
      const id = Number(params.id);
      const emails: Record<number, string> = {
        [PROVIDER_ID]: 'provider@example.com',
        101: 'reporter-101@example.com',
        102: 'reporter-102@example.com',
        103: 'reporter-103@example.com',
      };
      return HttpResponse.json(userFixture(id, emails[id] ?? `user-${id}@example.com`));
    }),
    http.patch('*/api/reports/:id', async ({ params, request }) => {
      const body = await request.json();
      onPatch?.(String(params.id), body);
      return HttpResponse.json({ id: Number(params.id), status: 'RESOLVED' }, { status: 200 });
    }),
  );
}

function renderPage(productId: number = PRODUCT_ID) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[`/admin/reports/by-product/${productId}`]}>
          <Routes>
            <Route path="/admin/reports/by-product/:productId" element={<AdminReportsByProductPage />} />
          </Routes>
        </MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  setLanguage('es');
});

afterEach(() => {
  cleanup();
});

describe('AdminReportsByProductPage', () => {
  it('renders the report list with resolved reporter emails and the decorated summary counts', async () => {
    installHandlers();
    renderPage();

    await screen.findByText('reporter-101@example.com');
    expect(screen.getByText('reporter-102@example.com')).toBeInTheDocument();
    expect(screen.getByText('reporter-103@example.com')).toBeInTheDocument();

    // Stat pills read straight from the X-Rent-Slopes-Report-* headers, not from
    // counting the (possibly partial) visible page content.
    expect(screen.getByText('Pendientes').previousSibling).toHaveTextContent('2');
    expect(screen.getByText('Resueltos').previousSibling).toHaveTextContent('1');
    expect(screen.getByText('Rechazados').previousSibling).toHaveTextContent('0');

    expect(screen.getByText('provider@example.com')).toBeInTheDocument();
  });

  it('bulk-resolves by firing exactly one PATCH per PENDING report visible on the page', async () => {
    const patched: Array<{ id: string; body: unknown }> = [];
    installHandlers({ onPatch: (id, body) => patched.push({ id, body }) });
    renderPage();

    await screen.findByText('reporter-101@example.com');

    fireEvent.change(screen.getByLabelText('Resolución'), { target: { value: 'PRODUCT_PAUSED' } });
    fireEvent.change(screen.getByLabelText('Motivo (opcional, para auditoría)'), {
      target: { value: 'Contenido reiteradamente inapropiado.' },
    });
    fireEvent.click(screen.getByRole('checkbox'));
    fireEvent.click(screen.getByRole('button', { name: 'Resolver todos los pendientes' }));

    await waitFor(() => {
      expect(patched).toHaveLength(2);
    });
    expect(patched.map((p) => p.id).sort()).toEqual(['1', '2']);
    expect(patched[0].body).toEqual({ resolution: 'PRODUCT_PAUSED', reason: 'Contenido reiteradamente inapropiado.' });
  });

  it('blocks submit until the confirmation checkbox is checked', async () => {
    installHandlers();
    renderPage();

    await screen.findByText('reporter-101@example.com');

    const submit = screen.getByRole('button', { name: 'Resolver todos los pendientes' });
    expect(submit).toBeDisabled();

    fireEvent.change(screen.getByLabelText('Resolución'), { target: { value: 'PRODUCT_PAUSED' } });
    expect(submit).toBeDisabled();

    fireEvent.click(screen.getByRole('checkbox'));
    expect(submit).not.toBeDisabled();
  });

  it('disables every bulk-form input when the logged admin has a conflict of interest', async () => {
    installHandlers({
      reports: [
        reportFixture({ id: 1, status: 'PENDING', reporterId: 101, conflictOfInterest: true }),
        reportFixture({ id: 2, status: 'PENDING', reporterId: 102, conflictOfInterest: true }),
      ],
      summary: { pending: 2, resolved: 0, rejected: 0 },
    });
    renderPage();

    await screen.findByText('reporter-101@example.com');
    await screen.findByText('No podés moderar tu propio producto');

    expect(screen.getByLabelText('Resolución')).toBeDisabled();
    expect(screen.getByLabelText('Motivo (opcional, para auditoría)')).toBeDisabled();
    expect(screen.getByRole('checkbox')).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Resolver todos los pendientes' })).toBeDisabled();
  });

  it('replaces the bulk-action panel with a success callout once there is nothing pending', async () => {
    installHandlers({
      reports: [reportFixture({ id: 3, status: 'RESOLVED', reporterId: 103 })],
      summary: { pending: 0, resolved: 1, rejected: 0 },
    });
    renderPage();

    await screen.findByText('No hay reportes pendientes para este producto.');
    expect(screen.queryByLabelText('Resolución')).not.toBeInTheDocument();
  });

  it('shows the product 404 page when the product does not exist', async () => {
    server.use(
      http.get('*/api/products/:id', () =>
        HttpResponse.json([{ errorMessage: 'not found' }], { status: 404 }),
      ),
      http.get('*/api/reports', () => HttpResponse.json([], { status: 200, headers: { 'X-Total-Count': '0' } })),
    );
    renderPage(999);

    await waitFor(() => {
      expect(screen.getByTestId('error-page')).toHaveAttribute('data-code', '404');
    });
  });
});
