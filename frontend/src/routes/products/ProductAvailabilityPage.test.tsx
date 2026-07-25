// ProductAvailabilityPage.test.tsx — S-F1.4 done-test (`05 §S-F1.4`).
//
// No `<AuthProvider>`/token needed: this page never calls `useAuth()` or
// `getCurrentUserId()` — ownership is entirely a function of what the
// `GET /products/{id}/availability` response contains (`01 §5` payload-by-role),
// so the "not owner" scenario is exercised simply by mocking a response
// without `rents`.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { setLanguage } from '../../i18n';
import { ProductAvailabilityPage } from './ProductAvailabilityPage';

const PRODUCT_ID = 101;

interface AvailabilityRentFixture {
  id: number;
  from: string;
  to: string;
  renterName: string;
  totalPrice: number;
  currency: 'ARS' | 'USD' | 'EUR';
  status: string;
}

interface AvailabilityFixture {
  paused: boolean;
  defaultPrice: number;
  currency: 'ARS' | 'USD' | 'EUR';
  specialPrices: Array<{ from: string; to: string; amount: number }>;
  pausedRanges: Array<{ from: string; to: string }>;
  rents?: AvailabilityRentFixture[];
}

function pad(n: number): string {
  return String(n).padStart(2, '0');
}

const now = new Date();
const CURRENT_YEAR = now.getFullYear();
const CURRENT_MONTH = now.getMonth(); // 0-based

function isoInCurrentMonth(day: number): string {
  return `${CURRENT_YEAR}-${pad(CURRENT_MONTH + 1)}-${pad(day)}`;
}

const RENT_A: AvailabilityRentFixture = {
  id: 1,
  from: isoInCurrentMonth(5),
  to: isoInCurrentMonth(10),
  renterName: 'Juana Pérez',
  totalPrice: 250,
  currency: 'USD',
  status: 'PENDING',
};

const RENT_B: AvailabilityRentFixture = {
  id: 2,
  from: isoInCurrentMonth(15),
  to: isoInCurrentMonth(16),
  renterName: 'Carlos Ruiz',
  totalPrice: 90,
  currency: 'USD',
  status: 'APPROVED',
};

function makeFixture(overrides: Partial<AvailabilityFixture> = {}): AvailabilityFixture {
  return {
    paused: false,
    defaultPrice: 45,
    currency: 'USD',
    specialPrices: [],
    pausedRanges: [],
    rents: [RENT_A, RENT_B],
    ...overrides,
  };
}

function mockAvailability(fixture: AvailabilityFixture): void {
  server.use(
    http.get('*/api/products/:id/availability', () => HttpResponse.json(fixture, { status: 200 })),
  );
}

function renderPage(initialPath = `/products/${PRODUCT_ID}/availability`) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route path="/products/:id/availability" element={<ProductAvailabilityPage />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

function highlightedCalendarDates(container: HTMLElement): string[] {
  return Array.from(container.querySelectorAll('.avail-calendar__day-cell--highlighted'))
    .map((el) => el.getAttribute('aria-label'))
    .filter((v): v is string => v != null)
    .sort();
}

function expectedRangeDates(from: string, to: string): string[] {
  const dates: string[] = [];
  const [, , fromDay] = from.split('-').map(Number);
  const [, , toDay] = to.split('-').map(Number);
  for (let day = fromDay; day <= toDay; day++) {
    dates.push(isoInCurrentMonth(day));
  }
  return dates.sort();
}

beforeEach(() => {
  setLanguage('es');
});

afterEach(() => {
  cleanup();
});

describe('ProductAvailabilityPage', () => {
  it('renders the owner view: calendar + rent list with renter name, dates, price and status badge', async () => {
    mockAvailability(makeFixture());
    renderPage();

    expect(await screen.findByText('Juana Pérez')).toBeInTheDocument();
    expect(screen.getByText('Carlos Ruiz')).toBeInTheDocument();
    expect(screen.getByText('Pendiente')).toBeInTheDocument();
    expect(screen.getByText('Aprobada')).toBeInTheDocument();
    // US$ + narrow-no-break-space + amount, no decimals for whole numbers.
    expect(screen.getByText(/US\$\s*250/)).toBeInTheDocument();
    expect(screen.getByText(/US\$\s*90/)).toBeInTheDocument();
  });

  it('renders a 403 error page when the response has no `rents` (not the owner)', async () => {
    mockAvailability({
      paused: false,
      defaultPrice: 45,
      currency: 'USD',
      specialPrices: [],
      pausedRanges: [],
      // `rents` intentionally omitted — public payload shape.
    });
    renderPage();

    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '403');
  });

  it('renders a 404 error page for a non-numeric product id, without ever calling the API', async () => {
    server.use(
      http.get('*/api/products/:id/availability', () => {
        throw new Error('should not be called for an invalid id');
      }),
    );
    renderPage('/products/not-a-number/availability');

    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '404');
  });

  it('shows the paused banner if and only if the loaded product has paused=true', async () => {
    mockAvailability(makeFixture({ paused: true }));
    renderPage();

    expect(await screen.findByText('Juana Pérez')).toBeInTheDocument();
    expect(
      screen.getByText(
        'Este producto está pausado indefinidamente y no aparece en el catálogo. Las reservas existentes siguen activas.',
      ),
    ).toBeInTheDocument();
  });

  it('does not show the paused banner when paused=false', async () => {
    mockAvailability(makeFixture({ paused: false }));
    renderPage();

    expect(await screen.findByText('Juana Pérez')).toBeInTheDocument();
    expect(
      screen.queryByText(
        'Este producto está pausado indefinidamente y no aparece en el catálogo. Las reservas existentes siguen activas.',
      ),
    ).not.toBeInTheDocument();
  });

  it('the "Gestionar pausas" link navigates to /products/:id/pauses?from=availability', async () => {
    mockAvailability(makeFixture());
    renderPage();

    const link = await screen.findByRole('link', { name: /Gestionar pausas/ });
    expect(link).toHaveAttribute('href', `/products/${PRODUCT_ID}/pauses?from=availability`);
  });

  it('navigating the calendar to a month with no overlapping rents hides the cards and shows the empty-month message; navigating back shows them again', async () => {
    mockAvailability(makeFixture());
    renderPage();

    expect(await screen.findByText('Juana Pérez')).toBeInTheDocument();

    fireEvent.click(screen.getByLabelText('Mes siguiente'));

    expect(screen.queryByText('Juana Pérez')).not.toBeInTheDocument();
    expect(screen.queryByText('Carlos Ruiz')).not.toBeInTheDocument();
    expect(screen.getByText('No hay reservas para este mes.')).toBeInTheDocument();

    fireEvent.click(screen.getByLabelText('Mes anterior'));

    expect(screen.getByText('Juana Pérez')).toBeInTheDocument();
    expect(screen.getByText('Carlos Ruiz')).toBeInTheDocument();
    expect(screen.queryByText('No hay reservas para este mes.')).not.toBeInTheDocument();
  });

  it('shows the "no active reservations" message (not the month-specific one) when the product has zero rents', async () => {
    mockAvailability(makeFixture({ rents: [] }));
    renderPage();

    expect(await screen.findByText('No hay reservas activas para este producto.')).toBeInTheDocument();
    expect(screen.queryByText('No hay reservas para este mes.')).not.toBeInTheDocument();
  });

  it('hovering a rent card highlights exactly the calendar cells within its [from,to] range and no others', async () => {
    mockAvailability(makeFixture());
    const { container } = renderPage();

    const card = (await screen.findByText('Juana Pérez')).closest('a') as HTMLElement;
    expect(card).not.toBeNull();

    expect(highlightedCalendarDates(container)).toEqual([]);

    fireEvent.mouseEnter(card);

    const expected = expectedRangeDates(RENT_A.from, RENT_A.to);
    expect(highlightedCalendarDates(container)).toEqual(expected);

    // Hovering RENT_A must never highlight any of RENT_B's cells.
    const bDates = expectedRangeDates(RENT_B.from, RENT_B.to);
    for (const d of bDates) {
      expect(highlightedCalendarDates(container)).not.toContain(d);
    }

    fireEvent.mouseLeave(card);
    expect(highlightedCalendarDates(container)).toEqual([]);
  });

  it('hovering the other card highlights only its own range', async () => {
    mockAvailability(makeFixture());
    const { container } = renderPage();

    const cardB = (await screen.findByText('Carlos Ruiz')).closest('a') as HTMLElement;
    fireEvent.mouseEnter(cardB);

    expect(highlightedCalendarDates(container)).toEqual(expectedRangeDates(RENT_B.from, RENT_B.to));
  });

  it('the calendar legend labels are resolved via i18n (availability-specific keys, not the generic calendar ones)', async () => {
    mockAvailability(makeFixture());
    const { container } = renderPage();

    await screen.findByText('Juana Pérez');
    const legend = container.querySelector('.avail-calendar__legend') as HTMLElement;
    expect(within(legend).getByText('Alquilado')).toBeInTheDocument();
    expect(within(legend).getByText('Pausado por el proveedor')).toBeInTheDocument();
    expect(within(legend).getByText('Disponible')).toBeInTheDocument();
  });
});
