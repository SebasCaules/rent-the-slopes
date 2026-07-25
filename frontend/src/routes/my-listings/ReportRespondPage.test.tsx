// ReportRespondPage.test.tsx — S-F3.10 done-test (`05 §S-F3.10`, `04 V5 §11`).
//
// The MSW server starts EMPTY (`test/setup.ts`) — every test defines its own handlers for
// every endpoint this screen touches (`GET /reports/:id`, `GET /reports/:id/conversation`,
// `GET /products/:id`, `POST /reports/:id/conversation`), same convention as
// `RentReviewPage.test.tsx`.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { ToastProvider } from '../../components/ToastProvider';
import { ReportRespondPage } from './ReportRespondPage';

const REPORT_ID = 42;
const PRODUCT_ID = 101;
const PRODUCT_TITLE = 'Campera de esquí premium';
const ADMIN_QUESTION_TEXT = '¿Podés confirmar si la mancha reportada afecta el funcionamiento de la prenda?';

interface ReportOverrides {
  status?: 'PENDING' | 'RESOLVED' | 'REJECTED';
  hasAdminQuestion?: boolean;
  hasProviderResponse?: boolean;
  isAwaitingProviderResponse?: boolean;
}

function reportFixture(overrides: ReportOverrides = {}) {
  return {
    id: REPORT_ID,
    productId: PRODUCT_ID,
    status: 'PENDING',
    resolution: null,
    createdAt: '2026-07-10T09:00:00',
    resolvedAt: null,
    hasAdminQuestion: true,
    hasProviderResponse: false,
    isAwaitingProviderResponse: true,
    _links: {
      self: { href: `/api/reports/${REPORT_ID}` },
      conversation: { href: `/api/reports/${REPORT_ID}/conversation` },
    },
    ...overrides,
  };
}

function productFixture(overrides: Record<string, unknown> = {}) {
  return {
    id: PRODUCT_ID,
    title: PRODUCT_TITLE,
    description: 'Campera impermeable y térmica, ideal para pistas exigentes.',
    location: 'BARILOCHE',
    condition: 'LIKE_NEW',
    size: 'M',
    brand: 'Rossignol',
    gender: 'UNISEX',
    category: 'JACKET',
    paymentPreference: 'BOTH',
    status: 'ACTIVE',
    createdAt: '2026-05-10T14:30:00',
    providerId: 2,
    defaultPrice: { id: 9101, priceFrom: '2020-01-01', priceTo: null, amount: 25, currency: 'USD' },
    effectivePrice: { id: 9101, priceFrom: '2020-01-01', priceTo: null, amount: 25, currency: 'USD' },
    rating: 4.5,
    ratingCount: 12,
    imageIds: [9101, 9102],
    pickupSpots: [],
    _links: {
      self: { href: `/api/products/${PRODUCT_ID}` },
      provider: { href: '/api/users/2' },
      images: { href: `/api/products/${PRODUCT_ID}/images` },
      quote: { href: `/api/products/${PRODUCT_ID}/quote` },
      availability: { href: `/api/products/${PRODUCT_ID}/availability` },
    },
    ...overrides,
  };
}

function mockReport(overrides: ReportOverrides = {}): void {
  server.use(http.get('*/api/reports/:id', () => HttpResponse.json(reportFixture(overrides), { status: 200 })));
}

function mockReportNotFound(): void {
  server.use(
    http.get('*/api/reports/:id', () =>
      HttpResponse.json([{ errorMessage: 'Reporte no encontrado.' }], { status: 404 }),
    ),
  );
}

function mockConversation(hasAdminQuestion = true): void {
  const messages = hasAdminQuestion
    ? [
        {
          author: 'ADMIN' as const,
          text: ADMIN_QUESTION_TEXT,
          createdAt: '2026-07-10T10:00:00',
          _links: { report: { href: `/api/reports/${REPORT_ID}` } },
        },
      ]
    : [];
  server.use(
    http.get('*/api/reports/:id/conversation', () =>
      HttpResponse.json(messages, { status: 200, headers: { 'X-Total-Count': String(messages.length) } }),
    ),
  );
}

function mockProduct(overrides: Record<string, unknown> = {}): void {
  server.use(http.get('*/api/products/:id', () => HttpResponse.json(productFixture(overrides), { status: 200 })));
}

/** `POST /reports/:id/conversation` — mirrors the real `@NotBlank @Size(min=10,max=2000)` field
 * validation on `text` when `enforceMinLength` is set, so the "gate below 10 chars" test exercises
 * the real server error path instead of a hand-rolled stub message. */
function mockRespond(status: number, body: Record<string, unknown>[] | null, enforceMinLength = false): void {
  server.use(
    http.post('*/api/reports/:id/conversation', async ({ request }) => {
      if (enforceMinLength) {
        const parsed = (await request.json()) as { text?: string };
        if (!parsed.text || parsed.text.trim().length < 10) {
          return HttpResponse.json(
            [{ field: 'response', errorMessage: 'La respuesta debe tener al menos 10 caracteres.' }],
            { status: 400 },
          );
        }
      }
      return body ? HttpResponse.json(body, { status }) : new HttpResponse(null, { status });
    }),
  );
}

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-path">{location.pathname}</div>;
}

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[`/my-listings/reports/${REPORT_ID}`]}>
          <LocationProbe />
          <Routes>
            <Route path="/my-listings/reports/:reportId" element={<ReportRespondPage />} />
            <Route path="/my-listings/reports" element={<div data-testid="reports-dashboard" />} />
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

describe('ReportRespondPage — render', () => {
  it('shows the admin question and the reported product card', async () => {
    mockReport();
    mockConversation();
    mockProduct();

    renderPage();

    expect(await screen.findByText(ADMIN_QUESTION_TEXT)).toBeInTheDocument();
    expect(await screen.findByText(PRODUCT_TITLE)).toBeInTheDocument();
    // Privacy note is always visible above the form.
    expect(screen.getByText('Tu respuesta llega al administrador sin filtros')).toBeInTheDocument();
  });

  it('renders an ErrorPage when the report cannot be loaded (404)', async () => {
    mockReportNotFound();
    // The conversation query is enabled off the URL's reportId, independent of whether the
    // report itself loads (same parallel-fetch shape as `adminReportDetail.ts#useReportConversation`)
    // — mocked here too so the fired-in-parallel request doesn't surface as MSW noise.
    mockConversation();

    renderPage();

    expect(await screen.findByText('¡Fuera de pista!')).toBeInTheDocument();
  });
});

describe('ReportRespondPage — confirm modal gate', () => {
  it('does not open the confirm modal below 10 characters and shows the server validation error', async () => {
    mockReport();
    mockConversation();
    mockProduct();
    mockRespond(400, null, true);

    renderPage();
    await screen.findByText(ADMIN_QUESTION_TEXT);

    fireEvent.change(screen.getByLabelText('Tu respuesta'), { target: { value: 'short' } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar respuesta' }));

    // The confirm modal never appears — the real submit runs instead and surfaces the
    // server's own field validation message.
    expect(screen.queryByText('¿Enviar la respuesta?')).not.toBeInTheDocument();
    expect(await screen.findByText('La respuesta debe tener al menos 10 caracteres.')).toBeInTheDocument();
    expect(screen.getByTestId('location-path')).toHaveTextContent(`/my-listings/reports/${REPORT_ID}`);
  });

  it('opens the confirm modal at 10 characters or more', async () => {
    mockReport();
    mockConversation();
    mockProduct();
    mockRespond(201, null);

    renderPage();
    await screen.findByText(ADMIN_QUESTION_TEXT);

    fireEvent.change(screen.getByLabelText('Tu respuesta'), { target: { value: 'x'.repeat(10) } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar respuesta' }));

    expect(await screen.findByText('¿Enviar la respuesta?')).toBeInTheDocument();
  });
});

describe('ReportRespondPage — submit outcomes', () => {
  it('shows an inline conflict callout without navigating away on 409', async () => {
    mockReport();
    mockConversation();
    mockProduct();
    mockRespond(409, [{ errorMessage: 'Ya respondiste este reporte o su estado cambió.' }]);

    renderPage();
    await screen.findByText(ADMIN_QUESTION_TEXT);

    fireEvent.change(screen.getByLabelText('Tu respuesta'), {
      target: { value: 'Ya la pausé, subo fotos nuevas.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar respuesta' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Sí, enviar respuesta' }));

    expect(await screen.findByText('No se pudo enviar tu respuesta')).toBeInTheDocument();
    expect(screen.getByText('Ya respondiste este reporte o su estado cambió.')).toBeInTheDocument();
    // Still on the same screen — no navigation happened (exact match: a plain "contains" check
    // would trivially pass against the reportId-suffixed URL too).
    expect(screen.getByTestId('location-path').textContent).toBe(`/my-listings/reports/${REPORT_ID}`);
    expect(screen.queryByTestId('reports-dashboard')).not.toBeInTheDocument();
  });

  it('navigates to /my-listings/reports with a success toast on 201', async () => {
    mockReport();
    mockConversation();
    mockProduct();
    mockRespond(201, null);

    renderPage();
    await screen.findByText(ADMIN_QUESTION_TEXT);

    fireEvent.change(screen.getByLabelText('Tu respuesta'), {
      target: { value: 'Ya la pausé, subo fotos nuevas.' },
    });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar respuesta' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Sí, enviar respuesta' }));

    await waitFor(() => expect(screen.getByTestId('location-path').textContent).toBe('/my-listings/reports'));
    expect(screen.getByTestId('reports-dashboard')).toBeInTheDocument();
    expect(await screen.findByText('Tu respuesta fue enviada al administrador.')).toBeInTheDocument();
  });
});
