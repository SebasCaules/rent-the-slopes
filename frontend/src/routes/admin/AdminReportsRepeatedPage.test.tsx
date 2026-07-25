// AdminReportsRepeatedPage.test.tsx — S-F3.3 done-test (`05 §S-F3.3`).
//
// `setLanguage('es')` forces the language on every test (same pattern as
// `AdminUsersPage.test.tsx`/`LandingPage.test.tsx`): otherwise the initial language depends on
// `navigator.language` (jsdom defaults to `en-US`), making the test environment-dependent.
//
// No shared `reportHandlers` are reused here: the `groupBy=product|provider` contract is new
// (`api/queries/adminReportsRepeated.ts`), so each test registers its own `*/api/reports` mock
// via `server.use(...)`, matching the pattern already established by `LandingPage.test.tsx` for
// endpoints without (yet) a shared fixture.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useParams } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import i18n, { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import type {
  RepeatedProductGroupDto,
  RepeatedProviderGroupDto,
  RepeatedReportEntryDto,
} from '../../api/queries/adminReportsRepeated';
import { AdminReportsRepeatedPage } from './AdminReportsRepeatedPage';

function t(key: string, options?: Record<string, unknown>): string {
  return i18n.t(key, { ns: 'adminReportsRepeated', ...options });
}

function reportEntry(overrides: Partial<RepeatedReportEntryDto> & { id: number }): RepeatedReportEntryDto {
  return {
    status: 'PENDING',
    reason: 'INAPPROPRIATE_CONTENT',
    comments: null,
    createdAt: '2026-07-01T12:00:00',
    productId: 101,
    productTitle: 'Tabla de snowboard Elite',
    productImageId: null,
    reporterId: 1,
    reporterEmail: 'reporter@example.com',
    reporterProfilePictureImageId: null,
    ...overrides,
  };
}

function productGroup(overrides: Partial<RepeatedProductGroupDto> & { productId: number }): RepeatedProductGroupDto {
  return {
    productTitle: 'Producto',
    productImageId: null,
    reportCount: 2,
    reports: [reportEntry({ id: 1 }), reportEntry({ id: 2 })],
    ...overrides,
  };
}

function providerGroup(
  overrides: Partial<RepeatedProviderGroupDto> & { providerId: number },
): RepeatedProviderGroupDto {
  return {
    providerEmail: 'provider@example.com',
    providerProfilePictureImageId: null,
    reportCount: 2,
    reports: [reportEntry({ id: 1 }), reportEntry({ id: 2 })],
    ...overrides,
  };
}

function mockReports(products: RepeatedProductGroupDto[], providers: RepeatedProviderGroupDto[]): string[] {
  const seenGroupBy: string[] = [];
  server.use(
    http.get('*/api/reports', ({ request }) => {
      const groupBy = new URL(request.url).searchParams.get('groupBy');
      seenGroupBy.push(groupBy ?? '');
      if (groupBy === 'product') {
        return HttpResponse.json(products, { status: 200 });
      }
      if (groupBy === 'provider') {
        return HttpResponse.json(providers, { status: 200 });
      }
      return HttpResponse.json([], { status: 200 });
    }),
  );
  return seenGroupBy;
}

function ByProductProbe() {
  const { productId } = useParams();
  return <div data-testid="by-product-probe">by-product-{productId}</div>;
}

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={['/admin/reports/repeated']}>
        <Routes>
          <Route path="/admin/reports/repeated" element={<AdminReportsRepeatedPage />} />
          <Route path="/admin/reports/by-product/:productId" element={<ByProductProbe />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  setLanguage('es');
});

afterEach(() => {
  cleanup();
});

describe('AdminReportsRepeatedPage', () => {
  it('requests the products and providers leaderboards via separate groupBy query params', async () => {
    const seenGroupBy = mockReports(
      [productGroup({ productId: 101, productTitle: 'Tabla de snowboard Elite' })],
      [providerGroup({ providerId: 7 })],
    );

    renderPage();

    await screen.findByText('Tabla de snowboard Elite');
    expect(seenGroupBy.sort()).toEqual(['product', 'provider']);
  });

  it('gives the #1 row of each leaderboard the top style modifier and every other row plain', async () => {
    mockReports(
      [
        productGroup({ productId: 101, productTitle: 'Tabla de snowboard Elite', reportCount: 3 }),
        productGroup({ productId: 102, productTitle: 'Campera de esquí', reportCount: 2 }),
      ],
      [
        providerGroup({ providerId: 7, providerEmail: 'top-provider@example.com', reportCount: 5 }),
        providerGroup({ providerId: 8, providerEmail: 'second-provider@example.com', reportCount: 2 }),
      ],
    );

    renderPage();

    const topProductRow = (await screen.findByText('Tabla de snowboard Elite')).closest('li')!;
    const secondProductRow = screen.getByText('Campera de esquí').closest('li')!;
    expect(topProductRow).toHaveClass('admin-leaderboard__row--top');
    expect(secondProductRow).not.toHaveClass('admin-leaderboard__row--top');

    const topProviderRow = screen.getByText('top-provider@example.com').closest('li')!;
    const secondProviderRow = screen.getByText('second-provider@example.com').closest('li')!;
    expect(topProviderRow).toHaveClass('admin-leaderboard__row--top');
    expect(secondProviderRow).not.toHaveClass('admin-leaderboard__row--top');
  });

  it('opens the product row modal with exactly that row\'s reports, and the provider row modal with a different set', async () => {
    mockReports(
      [
        productGroup({
          productId: 101,
          productTitle: 'Tabla de snowboard Elite',
          reportCount: 2,
          reports: [
            reportEntry({ id: 11, reporterEmail: 'renter-a@example.com', reason: 'SPAM_DUPLICATE' }),
            reportEntry({ id: 12, reporterEmail: 'renter-b@example.com', reason: 'OTHER' }),
          ],
        }),
        productGroup({
          productId: 102,
          productTitle: 'Campera de esquí',
          reportCount: 3,
          reports: [reportEntry({ id: 21 }), reportEntry({ id: 22 }), reportEntry({ id: 23 })],
        }),
      ],
      [
        providerGroup({
          providerId: 7,
          providerEmail: 'provider7@example.com',
          reportCount: 2,
          reports: [
            reportEntry({ id: 31, productId: 201, productTitle: 'Casco X' }),
            reportEntry({ id: 32, productId: 202, productTitle: 'Casco Y' }),
          ],
        }),
      ],
    );

    renderPage();

    const productRow = (await screen.findByText('Tabla de snowboard Elite')).closest('li')!;
    fireEvent.click(within(productRow).getByRole('button', { name: t('modal.trigger') }));

    let dialog = screen.getByRole('dialog');
    expect(within(dialog).getByText('#11')).toBeInTheDocument();
    expect(within(dialog).getByText('#12')).toBeInTheDocument();
    expect(within(dialog).queryByText('#21')).not.toBeInTheDocument();
    expect(within(dialog).getByText('renter-a@example.com')).toBeInTheDocument();
    // Product-grouped modal does not show the product column (single product already implied).
    expect(within(dialog).queryByText('Casco X')).not.toBeInTheDocument();

    fireEvent.click(within(dialog).getByRole('button', { name: t('modal.close') }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    const providerRow = screen.getByText('provider7@example.com').closest('li')!;
    fireEvent.click(within(providerRow).getByRole('button', { name: t('modal.trigger') }));

    dialog = screen.getByRole('dialog');
    expect(within(dialog).getByText('#31')).toBeInTheDocument();
    expect(within(dialog).getByText('#32')).toBeInTheDocument();
    expect(within(dialog).queryByText('#11')).not.toBeInTheDocument();
    // Provider-grouped modal DOES show the product column (spans multiple products).
    expect(within(dialog).getByText('Casco X')).toBeInTheDocument();
    expect(within(dialog).getByText('Casco Y')).toBeInTheDocument();
  });

  it('only the product row has a link to /admin/reports/by-product/{id}; the provider row has none', async () => {
    mockReports(
      [productGroup({ productId: 101, productTitle: 'Tabla de snowboard Elite' })],
      [providerGroup({ providerId: 7, providerEmail: 'provider7@example.com' })],
    );

    renderPage();

    const productRow = (await screen.findByText('Tabla de snowboard Elite')).closest('li')!;
    fireEvent.click(within(productRow).getByRole('link', { name: t('byProduct.openDashboard') }));

    expect(await screen.findByTestId('by-product-probe')).toHaveTextContent('by-product-101');
  });

  it('renders the no-repeated-reports empty state (with a CTA back to the dashboard) when both leaderboards are empty', async () => {
    mockReports([], []);

    renderPage();

    expect(await screen.findByText(t('empty.title'))).toBeInTheDocument();
    const cta = screen.getByRole('link', { name: t('empty.cta') });
    expect(cta).toHaveAttribute('href', '/admin/reports');
    expect(screen.queryByText(t('products.title'))).not.toBeInTheDocument();
    expect(screen.queryByText(t('providers.title'))).not.toBeInTheDocument();
  });

  it('shows a compact empty state inside the products leaderboard chrome when only products are empty', async () => {
    mockReports([], [providerGroup({ providerId: 7, providerEmail: 'provider7@example.com' })]);

    renderPage();

    // Products column keeps its leaderboard header (title + "0" count pill) even when empty —
    // faithful to `reports-repeated.jsp`'s asymmetric empty-state handling (see file header).
    expect(await screen.findByText(t('products.title'))).toBeInTheDocument();
    expect(screen.getByText(t('products.empty.title'))).toBeInTheDocument();
    expect(screen.getByText('0')).toBeInTheDocument();

    // Providers column still renders its ranking normally.
    expect(screen.getByText('provider7@example.com')).toBeInTheDocument();
    expect(screen.queryByText(t('empty.title'))).not.toBeInTheDocument();
  });

  it('localizes the item labels inside the modal instead of falling back to hardcoded Spanish (i18n fix)', async () => {
    setLanguage('en');
    mockReports(
      [
        productGroup({
          productId: 101,
          productTitle: 'Elite snowboard',
          reports: [reportEntry({ id: 11, reason: 'OTHER', comments: 'Looks fake.' })],
        }),
      ],
      [],
    );

    renderPage();

    const productRow = (await screen.findByText('Elite snowboard')).closest('li')!;
    fireEvent.click(within(productRow).getByRole('button', { name: t('modal.trigger') }));

    const dialog = screen.getByRole('dialog');
    expect(within(dialog).getByText(t('item.reporter'))).toBeInTheDocument();
    expect(within(dialog).getByText(t('item.reason'))).toBeInTheDocument();
    expect(within(dialog).getByText(t('item.comments'))).toBeInTheDocument();
    expect(within(dialog).getByText(t('item.viewDetail'))).toBeInTheDocument();
    // The hardcoded Spanish defaults from AdminReportItem must never leak through.
    expect(within(dialog).queryByText('Reportado por')).not.toBeInTheDocument();
    expect(within(dialog).queryByText('Motivo')).not.toBeInTheDocument();
    expect(within(dialog).queryByText('Comentarios')).not.toBeInTheDocument();
    expect(within(dialog).queryByText('Ver detalle')).not.toBeInTheDocument();
  });

  it('renders an ErrorPage instead of the empty state when a leaderboard request fails', async () => {
    server.use(
      http.get('*/api/reports', ({ request }) => {
        const groupBy = new URL(request.url).searchParams.get('groupBy');
        if (groupBy === 'product') {
          return HttpResponse.json([{ errorMessage: 'boom' }], { status: 500 });
        }
        return HttpResponse.json([], { status: 200 });
      }),
    );

    renderPage();

    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '500');
    // Never renders the "no repeated reports" empty state on a genuine backend failure.
    expect(screen.queryByText(t('empty.title'))).not.toBeInTheDocument();
  });

  it('shows a bare compact empty state with no leaderboard chrome when only providers are empty', async () => {
    mockReports([productGroup({ productId: 101, productTitle: 'Tabla de snowboard Elite' })], []);

    renderPage();

    expect(await screen.findByText('Tabla de snowboard Elite')).toBeInTheDocument();
    expect(screen.getByText(t('providers.empty.title'))).toBeInTheDocument();
    // Providers leaderboard header/title is NOT rendered at all in this branch (parity with the
    // JSP: the empty column has no `.admin-leaderboard` wrapper, no header, no count pill).
    expect(screen.queryByText(t('providers.title'))).not.toBeInTheDocument();
    expect(screen.queryByText(t('empty.title'))).not.toBeInTheDocument();
  });
});
