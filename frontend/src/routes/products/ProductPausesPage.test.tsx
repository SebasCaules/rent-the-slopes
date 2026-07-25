// ProductPausesPage.test.tsx — S-F1.10 done-test (`05 §S-F1.10`).
//
// `setLanguage('es')` forces the language per test — same rationale as
// `AdminUsersPage.test.tsx`/`useDocumentTitle.test.ts` (jsdom's default
// `navigator.language` is `en-US`, which would make the initial language
// environment-dependent otherwise).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { ToastProvider } from '../../components/ToastProvider';
import { ProductPausesPage } from './ProductPausesPage';

const PRODUCT_ID = 101;
const PRODUCT_TITLE = 'Campera de esquí premium';

interface PauseFixture {
  id: number;
  pauseFrom: string;
  pauseTo: string;
  _links: { self: { href: string } };
}

interface RentFixture {
  id: number;
  from: string;
  to: string;
  renterName: string;
  totalPrice: number;
  currency: 'ARS' | 'USD' | 'EUR';
  status: string;
}

function pad(n: number): string {
  return String(n).padStart(2, '0');
}

// Two years ahead of "today" so every fixture date is unambiguously in the
// future regardless of when the test runs (DateRangePicker defaults to
// allowPast=false) — same trick as DateRangePicker.test.tsx /
// ProductAvailabilityPage.test.tsx.
const now = new Date();
const YEAR = now.getFullYear() + 2;
const MONTH = now.getMonth(); // 0-based

function futureIso(day: number): string {
  return `${YEAR}-${pad(MONTH + 1)}-${pad(day)}`;
}

function displayDate(day: number): string {
  return `${pad(day)}/${pad(MONTH + 1)}/${YEAR}`;
}

const PAUSE_1: PauseFixture = {
  id: 501,
  pauseFrom: futureIso(5),
  pauseTo: futureIso(10),
  _links: { self: { href: `/api/products/${PRODUCT_ID}/pauses/501` } },
};

const PAUSE_2: PauseFixture = {
  id: 502,
  pauseFrom: futureIso(20),
  pauseTo: futureIso(22),
  _links: { self: { href: `/api/products/${PRODUCT_ID}/pauses/502` } },
};

const RENT_A: RentFixture = {
  id: 1,
  from: futureIso(15),
  to: futureIso(16),
  renterName: 'Juana Pérez',
  totalPrice: 100,
  currency: 'USD',
  status: 'APPROVED',
};

let pausesDb: PauseFixture[] = [];
let nextPauseId = 900;

/** Stateful `/pauses` handlers (mirrors `test/msw/handlers.ts`'s in-memory-db pattern, scoped to this file). */
function mockPausesResource(initial: PauseFixture[]): void {
  pausesDb = [...initial];
  server.use(
    http.get('*/api/products/:id/pauses', () => HttpResponse.json(pausesDb, { status: 200 })),
    http.post('*/api/products/:id/pauses', async ({ request }) => {
      const body = (await request.json()) as { pauseFrom: string; pauseTo: string };
      const id = nextPauseId++;
      pausesDb.push({
        id,
        pauseFrom: body.pauseFrom,
        pauseTo: body.pauseTo,
        _links: { self: { href: `/api/products/${PRODUCT_ID}/pauses/${id}` } },
      });
      return new HttpResponse(null, {
        status: 201,
        headers: { Location: `/api/products/${PRODUCT_ID}/pauses/${id}` },
      });
    }),
    http.delete('*/api/products/:id/pauses/:pauseId', ({ params }) => {
      const id = Number(params.pauseId);
      pausesDb = pausesDb.filter((p) => p.id !== id);
      return new HttpResponse(null, { status: 204 });
    }),
  );
}

function mockAvailability(rents: RentFixture[] = []): void {
  server.use(
    http.get('*/api/products/:id/availability', () =>
      HttpResponse.json(
        { paused: false, defaultPrice: 50, currency: 'USD', specialPrices: [], pausedRanges: [], rents },
        { status: 200 },
      ),
    ),
  );
}

function mockProductDetail(): void {
  server.use(
    http.get('*/api/products/:id', () => HttpResponse.json({ id: PRODUCT_ID, title: PRODUCT_TITLE }, { status: 200 })),
  );
}

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPage(initialPath = `/products/${PRODUCT_ID}/pauses`) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialPath]}>
          <Routes>
            <Route
              path="/products/:id/pauses"
              element={
                <>
                  <LocationProbe />
                  <ProductPausesPage />
                </>
              }
            />
          </Routes>
        </MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

function dayButton(grid: Element, day: number): HTMLButtonElement {
  const numberSpan = within(grid as HTMLElement).getByText(String(day), {
    selector: '.calendar-picker__day-number',
  });
  return numberSpan.closest('button') as HTMLButtonElement;
}

/** Opens the (single) DateRangePicker on this page and jumps 2 years ahead. */
function openPickerAndJumpTwoYears(): HTMLElement {
  fireEvent.click(screen.getByRole('textbox'));
  fireEvent.click(screen.getByLabelText('Año siguiente'));
  fireEvent.click(screen.getByLabelText('Año siguiente'));
  return document.querySelectorAll('.calendar-picker__grid')[0] as HTMLElement;
}

beforeEach(() => {
  setLanguage('es');
  mockProductDetail();
  mockAvailability([]);
  mockPausesResource([]);
});

afterEach(() => {
  cleanup();
});

describe('ProductPausesPage', () => {
  it('renders a 404 error page for a non-numeric product id, without ever calling the API', async () => {
    server.use(
      http.get('*/api/products/:id/pauses', () => {
        throw new Error('should not be called for an invalid id');
      }),
    );
    renderPage('/products/not-a-number/pauses');

    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '404');
  });

  it('renders a 403 error page when GET /pauses rejects a non-owner', async () => {
    server.use(
      http.get('*/api/products/:id/pauses', () => HttpResponse.json({ errorMessage: 'Forbidden' }, { status: 403 })),
    );
    renderPage();

    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '403');
  });

  it('with from=availability, the backHref points to /products/:id/availability and the label is the availability title', async () => {
    renderPage(`/products/${PRODUCT_ID}/pauses?from=availability`);

    const backLink = await screen.findByRole('link', { name: 'Disponibilidad del producto' });
    expect(backLink).toHaveAttribute('href', `/products/${PRODUCT_ID}/availability`);
  });

  it('without the from param, the backHref points to /products/:id and the label is the product title', async () => {
    renderPage();

    const backLink = await screen.findByRole('link', { name: PRODUCT_TITLE });
    expect(backLink).toHaveAttribute('href', `/products/${PRODUCT_ID}`);
  });

  it('shows the empty-state message when there are no pauses', async () => {
    renderPage();
    expect(await screen.findByText('No hay pausas programadas')).toBeInTheDocument();
  });

  it('renders each pause row with dd/MM/yyyy dates', async () => {
    mockPausesResource([PAUSE_1, PAUSE_2]);
    renderPage();

    expect(await screen.findByText(displayDate(5))).toBeInTheDocument();
    expect(screen.getByText(displayDate(10))).toBeInTheDocument();
    expect(screen.getByText(displayDate(20))).toBeInTheDocument();
    expect(screen.getByText(displayDate(22))).toBeInTheDocument();
  });

  it('the create calendar disables both this screen\'s own pauses (blockedRanges) and active reservations (rentedRanges)', async () => {
    mockPausesResource([PAUSE_1]);
    mockAvailability([RENT_A]);
    renderPage();

    await screen.findByText(displayDate(5));

    const grid = openPickerAndJumpTwoYears();
    expect(dayButton(grid, 7)).toBeDisabled(); // inside PAUSE_1 (5-10)
    expect(dayButton(grid, 15)).toBeDisabled(); // inside RENT_A (15-16), rentedBlocksSelection
    expect(dayButton(grid, 25)).not.toBeDisabled(); // free day
  });

  it('submitting a valid range calls POST with {pauseFrom,pauseTo} and the new row appears in the table', async () => {
    renderPage();
    await screen.findByText('No hay pausas programadas');

    const grid = openPickerAndJumpTwoYears();
    fireEvent.click(dayButton(grid, 5));
    fireEvent.click(dayButton(grid, 10));

    fireEvent.click(screen.getByRole('button', { name: 'Programar pausa' }));

    await waitFor(() => {
      expect(screen.queryByText('No hay pausas programadas')).not.toBeInTheDocument();
    });
    expect(screen.getByText(displayDate(5))).toBeInTheDocument();
    expect(screen.getByText(displayDate(10))).toBeInTheDocument();
  });

  it('submitting without a full range shows a validation error and does not call POST', async () => {
    let postCalled = false;
    server.use(
      http.post('*/api/products/:id/pauses', () => {
        postCalled = true;
        return new HttpResponse(null, { status: 201 });
      }),
    );
    renderPage();
    await screen.findByText('No hay pausas programadas');

    fireEvent.click(screen.getByRole('button', { name: 'Programar pausa' }));

    expect(await screen.findByText('Debes seleccionar un período de pausa')).toBeInTheDocument();
    expect(postCalled).toBe(false);
  });

  it('deleting a pause opens a confirm modal; confirming calls DELETE with that pause id and removes the row', async () => {
    mockPausesResource([PAUSE_1, PAUSE_2]);
    renderPage();

    const row1 = (await screen.findByText(displayDate(5))).closest('tr') as HTMLElement;
    fireEvent.click(within(row1).getByRole('button', { name: 'Eliminar' }));

    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('¿Eliminar esta pausa?')).toBeInTheDocument();

    fireEvent.click(within(dialog).getByRole('button', { name: 'Eliminar' }));

    await waitFor(() => {
      expect(screen.queryByText(displayDate(5))).not.toBeInTheDocument();
    });
    // The untouched row survives the refetch.
    expect(screen.getByText(displayDate(20))).toBeInTheDocument();
  });

  it('cancelling the delete confirm modal does not call DELETE and keeps the row', async () => {
    mockPausesResource([PAUSE_1]);
    let deleteCalled = false;
    server.use(
      http.delete('*/api/products/:id/pauses/:pauseId', () => {
        deleteCalled = true;
        return new HttpResponse(null, { status: 204 });
      }),
    );
    renderPage();

    const row = (await screen.findByText(displayDate(5))).closest('tr') as HTMLElement;
    fireEvent.click(within(row).getByRole('button', { name: 'Eliminar' }));

    const dialog = await screen.findByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Cancelar' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(screen.getByText(displayDate(5))).toBeInTheDocument();
    expect(deleteCalled).toBe(false);
  });

  it('the from=availability query param survives both the create and the delete mutation (no navigation resets it)', async () => {
    mockPausesResource([PAUSE_1]);
    renderPage(`/products/${PRODUCT_ID}/pauses?from=availability`);

    await screen.findByText(displayDate(5));
    expect(screen.getByTestId('location-search')).toHaveTextContent('from=availability');

    // Create.
    const grid = openPickerAndJumpTwoYears();
    fireEvent.click(dayButton(grid, 20));
    fireEvent.click(dayButton(grid, 22));
    fireEvent.click(screen.getByRole('button', { name: 'Programar pausa' }));

    await waitFor(() => expect(screen.getByText(displayDate(20))).toBeInTheDocument());
    expect(screen.getByTestId('location-search')).toHaveTextContent('from=availability');

    // Delete.
    const row = (await screen.findByText(displayDate(5))).closest('tr') as HTMLElement;
    fireEvent.click(within(row).getByRole('button', { name: 'Eliminar' }));
    const dialog = await screen.findByRole('dialog');
    fireEvent.click(within(dialog).getByRole('button', { name: 'Eliminar' }));

    await waitFor(() => {
      expect(screen.queryByText(displayDate(5))).not.toBeInTheDocument();
    });
    expect(screen.getByTestId('location-search')).toHaveTextContent('from=availability');
  });
});
