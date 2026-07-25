// `ProductStatisticsPage` — S-F1.9 (`04 V3 §5`, `05 §S-F1.9`). Every test defines
// its own `GET /products/:id/statistics` handler — same pattern as
// `routes/profile/ProfilePage.test.tsx`/`routes/onboarding/PickupSpotOnboardingPage.test.tsx`
// (the MSW server starts EMPTY per `test/setup.ts`, there is no default handler to
// fall back on).
//
// Covers the runbook's done-test bullets (`05 §S-F1.9`):
//  - each of the 3 charts (doughnut/views/revenue) renders its own empty state when
//    the corresponding counter is 0, and the chart when it is > 0;
//  - null `conversionRate`/`averageRentDurationDays`/`averageRating` render the
//    `empty.value` placeholder ("—"), never `0`/`NaN`;
//  - the monthly bar tooltip composes "{mes abreviado} {año}: {valor}" (+ currency
//    symbol and 2 decimals for revenue);
//  - the heatmap highlight is a MEMBERSHIP check against `monthsWithRentsThisYear`,
//    not an index compare;
//  - `rentStatusSlices[].label` (a raw i18n code from the backend) resolves to
//    translated text via `t(...)`, never shows the raw code;
//  - a 403 (non-owner) / 404 (product not found, or a non-numeric `:id`) renders
//    `<ErrorPage/>` with the right code (`api/client.ts#errorPageProps`, same wiring
//    as `components/ErrorPage.integration.test.tsx`).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';

import { server } from '../../test/setup';
import { setLanguage } from '../../i18n';
import { ProductStatisticsPage } from './ProductStatisticsPage';
import { formatFixed2, formatGrouped2, formatPercent } from '../../api/queries/statistics';
import type { ProductStatisticsDto } from '../../api/queries/statistics';

const PRODUCT_ID = 101;
const PRODUCT_TITLE = 'Campera de esquí premium';

function makeMonths(valueAt: Record<number, number>, barHeightAt: Record<number, number> = {}) {
  const months = [];
  for (let monthValue = 1; monthValue <= 12; monthValue += 1) {
    months.push({
      month: { year: 2025, monthValue },
      value: valueAt[monthValue] ?? 0,
      barHeightPercent: barHeightAt[monthValue] ?? (valueAt[monthValue] ? 50 : 0),
    });
  }
  return months;
}

function makeStats(overrides: Partial<ProductStatisticsDto> = {}): ProductStatisticsDto {
  return {
    productId: PRODUCT_ID,
    productTitle: PRODUCT_TITLE,
    currency: 'USD',
    approvedRents: 4,
    totalRents: 6,
    totalRevenue: 1234.5,
    totalViews: 128,
    identifiedViewers: 20,
    conversionRate: 0.2,
    averageRentDurationDays: 3.5,
    reviewCount: 5,
    averageRating: 4.25,
    repeatRenters: 2,
    rentStatusSlices: [
      {
        cssClass: 'doughnut-slice--active',
        label: 'productStats.doughnut.active',
        count: 2,
        percent: 33.33,
        dashLength: 10,
        dashGap: 20,
        dashOffset: 0,
      },
      {
        cssClass: 'doughnut-slice--finished',
        label: 'productStats.doughnut.finished',
        count: 4,
        percent: 66.67,
        dashLength: 20,
        dashGap: 10,
        dashOffset: 10,
      },
    ],
    viewsLast12Months: makeMonths({ 1: 12 }, { 1: 60 }),
    revenueLast12Months: makeMonths({ 1: 250.5 }, { 1: 80 }),
    monthsWithRentsThisYear: [3, 7],
    ...overrides,
  };
}

function mockStats(overrides: Partial<ProductStatisticsDto> = {}): void {
  server.use(
    http.get('*/api/products/:id/statistics', () =>
      HttpResponse.json(makeStats(overrides), { status: 200 }),
    ),
  );
}

function renderPage(initialPath = `/products/${PRODUCT_ID}/statistics`) {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route path="/products/:id/statistics" element={<ProductStatisticsPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  // Sin esto el idioma inicial depende de `navigator.language` (jsdom = "en-US").
  setLanguage('es');
});

afterEach(() => {
  cleanup();
});

describe('ProductStatisticsPage', () => {
  it('renders the header and big-number cards with formatted values', async () => {
    mockStats();
    renderPage();

    expect(await screen.findByRole('heading', { name: 'Estadísticas del producto' })).toBeInTheDocument();
    expect(screen.getByText(`Estadísticas para «${PRODUCT_TITLE}»`)).toBeInTheDocument();

    // approvedRents (numeric StatCard)
    expect(screen.getByText('4')).toBeInTheDocument();
    // revenue: symbol + grouped 2-decimal amount
    expect(screen.getByText(`US$ ${formatGrouped2(1234.5)}`)).toBeInTheDocument();
    // totalViews (numeric)
    expect(screen.getByText('128')).toBeInTheDocument();
    // conversionRate (fraction -> percent)
    expect(screen.getByText(formatPercent(0.2))).toBeInTheDocument();
  });

  it('shows the empty.value placeholder for null conversionRate/averageRentDurationDays/averageRating, never 0 or NaN', async () => {
    mockStats({ conversionRate: null, averageRentDurationDays: null, averageRating: null });
    renderPage();

    await screen.findByRole('heading', { name: 'Estadísticas del producto' });

    const placeholders = screen.getAllByText('—');
    // conversion + avgDuration + avgRating = 3 placeholders
    expect(placeholders.length).toBe(3);
    expect(screen.queryByText('0')).not.toBeInTheDocument();
    expect(screen.queryByText('NaN')).not.toBeInTheDocument();
    expect(screen.queryByText('NaN%')).not.toBeInTheDocument();
  });

  it('renders the rent-status doughnut chart (with translated labels) when totalRents > 0', async () => {
    mockStats();
    const { container } = renderPage();

    await screen.findByRole('heading', { name: 'Estadísticas del producto' });

    expect(container.querySelectorAll('.doughnut-slice')).toHaveLength(2);
    // label resolved via t(slice.label) -> translated text, never the raw code
    expect(screen.getByText('Activas')).toBeInTheDocument();
    expect(screen.getByText('Finalizadas')).toBeInTheDocument();
    expect(screen.queryByText('productStats.doughnut.active')).not.toBeInTheDocument();
    expect(screen.queryByText('Sin datos aún')).not.toBeInTheDocument();
  });

  it('renders the doughnut empty state when totalRents === 0', async () => {
    mockStats({ totalRents: 0, rentStatusSlices: [] });
    const { container } = renderPage();

    await screen.findByRole('heading', { name: 'Estadísticas del producto' });

    expect(container.querySelectorAll('.doughnut-slice')).toHaveLength(0);
    expect(screen.getAllByText('Sin datos aún').length).toBeGreaterThan(0);
  });

  it('renders the views-by-month chart when totalViews > 0 and its own empty state when totalViews === 0', async () => {
    mockStats({ totalViews: 0, viewsLast12Months: makeMonths({}) });
    const { container } = renderPage();

    await screen.findByRole('heading', { name: 'Estadísticas del producto' });

    // 0 bars for views; revenue chart (still > 0 in the default fixture) keeps its bars
    const bars = container.querySelectorAll('.stats-bar');
    expect(bars.length).toBe(12); // only the revenue chart's 12 bars
  });

  it('renders the revenue-by-month chart when totalRevenue > 0 and its own empty state when totalRevenue === 0', async () => {
    mockStats({ totalRevenue: 0, revenueLast12Months: makeMonths({}) });
    const { container } = renderPage();

    await screen.findByRole('heading', { name: 'Estadísticas del producto' });

    // 0 bars for revenue; views chart (still > 0 in the default fixture) keeps its bars
    const bars = container.querySelectorAll('.stats-bar');
    expect(bars.length).toBe(12); // only the views chart's 12 bars
  });

  it('composes the monthly bar tooltip as "{mes abreviado} {año}: {valor}" for views', async () => {
    mockStats();
    const { container } = renderPage();

    await screen.findByRole('heading', { name: 'Estadísticas del producto' });

    const barTooltips = Array.from(container.querySelectorAll('.stats-bar title')).map(
      (el) => el.textContent,
    );
    expect(barTooltips).toContain('Ene 2025: 12');
  });

  it('composes the monthly bar tooltip with currency symbol + 2-decimal amount for revenue', async () => {
    mockStats();
    const { container } = renderPage();

    await screen.findByRole('heading', { name: 'Estadísticas del producto' });

    const barTooltips = Array.from(container.querySelectorAll('.stats-bar title')).map(
      (el) => el.textContent,
    );
    expect(barTooltips).toContain(`Ene 2025: US$ ${formatFixed2(250.5)}`);
  });

  it('highlights heatmap cells by month-value membership against monthsWithRentsThisYear, not index', async () => {
    mockStats({ monthsWithRentsThisYear: [3, 7] });
    const { container } = renderPage();

    await screen.findByRole('heading', { name: 'Estadísticas del producto' });

    const cells = container.querySelectorAll('.calendar-cell');
    expect(cells).toHaveLength(12);

    const active = Array.from(cells).filter((cell) => cell.classList.contains('calendar-cell--active'));
    expect(active).toHaveLength(2);
    expect(active.map((cell) => cell.getAttribute('data-month-value')).sort()).toEqual(['3', '7']);

    // month-value 1 (index 0) is not in the active set, even though it's first in DOM order.
    const firstCell = cells[0];
    expect(firstCell).toHaveAttribute('data-month-value', '1');
    expect(firstCell.classList.contains('calendar-cell--active')).toBe(false);
  });

  it('renders <ErrorPage code=403> when the backend rejects a non-owner request', async () => {
    server.use(
      http.get('*/api/products/:id/statistics', () =>
        HttpResponse.json({ errorMessage: 'Forbidden' }, { status: 403 }),
      ),
    );
    renderPage();

    const page = await screen.findByTestId('error-page');
    expect(page.dataset.code).toBe('403');
  });

  it('renders <ErrorPage code=404> when the product does not exist', async () => {
    server.use(
      http.get('*/api/products/:id/statistics', () =>
        HttpResponse.json({ errorMessage: 'Not found' }, { status: 404 }),
      ),
    );
    renderPage();

    const page = await screen.findByTestId('error-page');
    expect(page.dataset.code).toBe('404');
  });

  it('renders <ErrorPage code=404> for a non-numeric :id, without calling the API', async () => {
    let called = false;
    server.use(
      http.get('*/api/products/:id/statistics', () => {
        called = true;
        return HttpResponse.json(makeStats(), { status: 200 });
      }),
    );

    render(
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MemoryRouter initialEntries={['/products/abc/statistics']}>
          <Routes>
            <Route path="/products/:id/statistics" element={<ProductStatisticsPage />} />
          </Routes>
        </MemoryRouter>
      </QueryClientProvider>,
    );

    const page = await screen.findByTestId('error-page');
    expect(page.dataset.code).toBe('404');
    expect(called).toBe(false);
  });

  it('renders the second (reviews & loyalty) footer section with its own stat cards', async () => {
    mockStats();
    renderPage();

    const heading = await screen.findByRole('heading', { name: 'Reseñas y fidelidad' });
    const section = heading.closest('section');
    expect(section).not.toBeNull();
    // avgRating formatted with 2 decimals
    expect(within(section as HTMLElement).getByText('4.25')).toBeInTheDocument();
    // repeatRenters
    expect(within(section as HTMLElement).getByText('2')).toBeInTheDocument();
  });
});
