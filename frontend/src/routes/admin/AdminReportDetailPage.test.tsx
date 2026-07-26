// AdminReportDetailPage.test.tsx — S-F3.5 done-test (`05 §S-F3.5`).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { ToastProvider } from '../../components/ToastProvider';
import { server } from '../../test/setup';
import { productHandlers, reportHandlers, adminActionHandlers, resetMockData } from '../../test/msw/handlers';
import { AdminReportDetailPage, selectReportHero } from './AdminReportDetailPage';

function renderPage(reportId: number) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[`/admin/reports/${reportId}`]}>
          <Routes>
            <Route path="/admin/reports/:reportId" element={<AdminReportDetailPage />} />
          </Routes>
        </MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  server.use(...reportHandlers, ...productHandlers, ...adminActionHandlers);
});

afterEach(() => {
  cleanup();
});

describe('selectReportHero (pure function — 5 state combinations)', () => {
  it('returns "conflict" when the admin is the provider of the reported product and the report is PENDING', () => {
    const result = selectReportHero({ status: 'PENDING', conflictOfInterest: true }, 'ACTIVE');
    expect(result).toBe('conflict');
  });

  it('returns "start" when PENDING, product exists and is not under review', () => {
    const result = selectReportHero({ status: 'PENDING', conflictOfInterest: false }, 'PAUSED');
    expect(result).toBe('start');
  });

  it('returns "active" when PENDING and the product is under review', () => {
    const result = selectReportHero({ status: 'PENDING', conflictOfInterest: false }, 'UNDER_REVIEW');
    expect(result).toBe('active');
  });

  it('returns "terminal" when the report is no longer PENDING', () => {
    const result = selectReportHero({ status: 'RESOLVED', conflictOfInterest: false }, 'ACTIVE');
    expect(result).toBe('terminal');
  });

  it('returns null when PENDING but the product is unavailable (no hero to show)', () => {
    const result = selectReportHero({ status: 'PENDING', conflictOfInterest: false }, undefined);
    expect(result).toBeNull();
  });
});

describe('AdminReportDetailPage', () => {
  it('renders the "start" hero for a PENDING report whose product is not under review', async () => {
    renderPage(1);

    await waitFor(() => {
      expect(screen.getByTestId('report-hero-start')).toBeInTheDocument();
    });
    expect(screen.getByText('Este reporte necesita una decisión')).toBeInTheDocument();
  });

  it('renders the "terminal" hero for an already-resolved report, and hides ask/resolve', async () => {
    renderPage(2);

    await waitFor(() => {
      expect(screen.getByTestId('report-hero-terminal')).toBeInTheDocument();
    });
    expect(screen.queryByLabelText('Acción a tomar')).not.toBeInTheDocument();
    expect(screen.queryByLabelText('Tu pregunta')).not.toBeInTheDocument();
  });

  it('renders the "active" hero when the product is under review', async () => {
    server.use(
      http.get('*/api/products/104', () =>
        HttpResponse.json({
          id: 104,
          title: 'Antiparras de alta gama',
          description: 'Lente doble anti-empañante, cambio rápido.',
          location: 'BARILOCHE',
          condition: 'NEW',
          size: null,
          brand: 'Oakley',
          gender: 'UNISEX',
          category: 'ACCESSORIES',
          paymentPreference: 'CASH',
          status: 'UNDER_REVIEW',
          createdAt: '2026-03-02T16:45:00',
          providerId: 2,
          defaultPrice: { id: 9104, priceFrom: '2020-01-01', priceTo: null, amount: 10, currency: 'EUR' },
          effectivePrice: { id: 9104, priceFrom: '2020-01-01', priceTo: null, amount: 10, currency: 'EUR' },
          rating: 0,
          ratingCount: 0,
          imageIds: [9105],
          pickupSpots: [],
          _links: {
            self: { href: '/api/products/104' },
            provider: { href: '/api/users/2' },
            images: { href: '/api/products/104/images' },
            quote: { href: '/api/products/104/quote' },
            availability: { href: '/api/products/104/availability' },
          },
        }),
      ),
    );

    renderPage(1);

    await waitFor(() => {
      expect(screen.getByTestId('report-hero-active')).toBeInTheDocument();
    });
  });

  it('renders the "product unavailable" state (no hero, empty-product copy, no broken product card/link) when GET /products/{id} 404s', async () => {
    server.use(
      http.get('*/api/products/104', () =>
        HttpResponse.json([{ errorMessage: 'Producto no encontrado.' }], { status: 404 }),
      ),
    );

    renderPage(1);

    // Sidebar "Producto reportado" panel falls back to the empty-state copy instead of
    // rendering a <ProductCard/> with undefined data.
    await waitFor(() => {
      expect(screen.getByText('El producto reportado ya no está disponible.')).toBeInTheDocument();
    });
    // Summary line keeps the id but drops the title link (no product to link to).
    expect(screen.queryByRole('link', { name: /Antiparras|Casco|Tabla/ })).not.toBeInTheDocument();
    expect(screen.getByText('(#104)')).toBeInTheDocument();
    // No hero renders for a PENDING report whose product is unavailable (selectReportHero
    // returns null — nothing actionable to show).
    expect(screen.queryByTestId('report-hero-start')).not.toBeInTheDocument();
    expect(screen.queryByTestId('report-hero-active')).not.toBeInTheDocument();
    expect(screen.queryByTestId('report-hero-terminal')).not.toBeInTheDocument();
    expect(screen.queryByTestId('report-hero-conflict')).not.toBeInTheDocument();
    // Ask-provider section requires productAvailable — must stay hidden, not crash.
    expect(screen.queryByLabelText('Tu pregunta')).not.toBeInTheDocument();
    // Resolve section only depends on report.status, so it still renders.
    expect(screen.getByLabelText('Acción a tomar')).toBeInTheDocument();
  });

  it('renders the "conflict" hero and disables resolve/ask inputs when the admin is the reported product\'s provider', async () => {
    server.use(
      http.get('*/api/reports/1', () =>
        HttpResponse.json({
          id: 1,
          productId: 104,
          reporterId: 1,
          reason: 'INAPPROPRIATE_CONTENT',
          comments: 'Las fotos no corresponden al producto real.',
          status: 'PENDING',
          resolution: null,
          createdAt: '2026-07-01T12:00:00',
          resolvedAt: null,
          resolvedByUserId: null,
          hasAdminQuestion: false,
          hasProviderResponse: false,
          isAwaitingProviderResponse: false,
          conflictOfInterest: true,
          _links: {
            self: { href: '/api/reports/1' },
            product: { href: '/api/products/104' },
            reporter: { href: '/api/users/1' },
            conversation: { href: '/api/reports/1/conversation' },
          },
        }),
      ),
    );

    renderPage(1);

    await waitFor(() => {
      expect(screen.getByTestId('report-hero-conflict')).toBeInTheDocument();
    });

    const questionField = (await screen.findByLabelText('Tu pregunta')) as HTMLTextAreaElement;
    expect(questionField).toBeDisabled();
    const resolutionField = screen.getByLabelText('Acción a tomar') as HTMLSelectElement;
    expect(resolutionField).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Enviar pregunta' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Confirmar acción' })).toBeDisabled();
  });

  it('does not open the confirm modal when the question is under 10 characters, and surfaces the server field error instead', async () => {
    server.use(
      http.post('*/api/reports/1/conversation', async ({ request }) => {
        const body = (await request.json()) as { text: string };
        if (body.text.trim().length < 10) {
          return HttpResponse.json(
            [{ field: 'text', errorMessage: 'La pregunta debe tener al menos 10 caracteres.' }],
            { status: 400 },
          );
        }
        return new HttpResponse(null, { status: 201 });
      }),
    );

    renderPage(1);

    const questionField = await screen.findByLabelText('Tu pregunta');
    fireEvent.change(questionField, { target: { value: 'short' } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar pregunta' }));

    await waitFor(() => {
      expect(screen.getByText('La pregunta debe tener al menos 10 caracteres.')).toBeInTheDocument();
    });
    expect(screen.queryByText('¿Enviar la pregunta?')).not.toBeInTheDocument();
  });

  it('opens the confirm modal when the question is 10+ characters', async () => {
    renderPage(1);

    const questionField = await screen.findByLabelText('Tu pregunta');
    fireEvent.change(questionField, { target: { value: 'Esta es una pregunta larga y válida' } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar pregunta' }));

    await waitFor(() => {
      expect(screen.getByText('¿Enviar la pregunta?')).toBeInTheDocument();
    });
  });

  it('keeps the resolve submit disabled until a resolution is picked', async () => {
    renderPage(1);

    const submitButton = await screen.findByRole('button', { name: 'Confirmar acción' });
    expect(submitButton).toBeDisabled();

    const resolutionField = screen.getByLabelText('Acción a tomar') as HTMLSelectElement;
    fireEvent.change(resolutionField, { target: { value: 'PRODUCT_PAUSED' } });

    await waitFor(() => {
      expect(submitButton).not.toBeDisabled();
    });
  });

  it('loads the timeline via GET /admin-actions?report={id}, newest-first, with the report creation pinned last', async () => {
    let capturedReportParam: string | null = null;
    server.use(
      http.get('*/api/admin-actions', ({ request }) => {
        const url = new URL(request.url);
        capturedReportParam = url.searchParams.get('report');
        return HttpResponse.json(
          [
            {
              id: 2,
              adminUserId: 3,
              actionType: 'REPORT_RESOLVED',
              targetType: 'REPORT',
              targetId: 2,
              reason: null,
              createdAt: '2026-06-22T10:05:00',
              _links: {
                self: { href: '/api/admin-actions/2' },
                admin: { href: '/api/users/3' },
                target: { href: '/api/reports/2' },
              },
            },
            {
              id: 1,
              adminUserId: 3,
              actionType: 'PRODUCT_PAUSED',
              targetType: 'PRODUCT',
              targetId: 101,
              reason: 'Reporte pendiente de revisión.',
              createdAt: '2026-06-22T10:00:00',
              _links: {
                self: { href: '/api/admin-actions/1' },
                admin: { href: '/api/users/3' },
                target: { href: '/api/products/101' },
              },
            },
          ],
          { status: 200, headers: { 'X-Total-Count': '2' } },
        );
      }),
    );

    renderPage(2);

    await waitFor(() => {
      expect(screen.getByText('Historial relacionado')).toBeInTheDocument();
    });

    const timeline = await screen.findByText('Reporte resuelto');
    const list = timeline.closest('ul');
    expect(list).not.toBeNull();
    const items = within(list as HTMLElement).getAllByRole('listitem');
    expect(items).toHaveLength(3);
    expect(within(items[0]).getByText('Reporte resuelto')).toBeInTheDocument();
    expect(within(items[1]).getByText('Producto pausado')).toBeInTheDocument();
    expect(within(items[2]).getByText('Reporte recibido')).toBeInTheDocument();

    expect(capturedReportParam).toBe('2');
  });
});
