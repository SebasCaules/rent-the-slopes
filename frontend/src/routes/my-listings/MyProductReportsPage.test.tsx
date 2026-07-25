// MyProductReportsPage.test.tsx — S-F3.9 done-test (`05 §S-F3.9`).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { productHandlers, reportHandlers, resetMockData } from '../../test/msw/handlers';
import { reports as reportsSeed } from '../../test/msw/fixtures';
import type { ReportDto } from '../../test/msw/fixtures';
import { MyProductReportsPage } from './MyProductReportsPage';

function LocationProbe() {
  const location = useLocation();
  return <div data-testid="location-search">{location.search}</div>;
}

function renderPage(initialPath: string) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialPath]}>
        <Routes>
          <Route
            path="/my-listings/products/:productId/reports"
            element={
              <>
                <LocationProbe />
                <MyProductReportsPage />
              </>
            }
          />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

function reportsHandler(items: ReportDto[]) {
  return http.get('*/api/reports', () =>
    HttpResponse.json(items, { status: 200, headers: { 'X-Total-Count': String(items.length) } }),
  );
}

function conversationHandler(reportId: number, messages: { author: 'ADMIN' | 'PROVIDER'; text: string; createdAt: string }[]) {
  return http.get(`*/api/reports/${reportId}/conversation`, () =>
    HttpResponse.json(messages, { status: 200, headers: { 'X-Total-Count': String(messages.length) } }),
  );
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  server.use(...productHandlers, ...reportHandlers);
});

afterEach(() => {
  cleanup();
});

describe('MyProductReportsPage', () => {
  it('renders the privacy callout and the empty state when the product has no reports', async () => {
    // Product 103 ("Set de esquís all-mountain") has zero reports in the seed data.
    renderPage('/my-listings/products/103/reports');

    await screen.findByText('Esta publicación no tiene reportes');
    expect(
      screen.getByText(/no mostramos quién hizo el reporte ni los comentarios/),
    ).toBeInTheDocument();
    // The aside still resolves and shows the product itself.
    await screen.findByText('Set de esquís all-mountain');
  });

  it('renders the report timeline oldest-first and never leaks the reporter identity/comments', async () => {
    // Report #2 (product 101): RESOLVED, full admin<->provider exchange, PRODUCT_PAUSED resolution.
    const { container } = renderPage('/my-listings/products/101/reports');

    await screen.findByText('Campera de esquí premium'); // aside product card
    await screen.findByText('¿Podés confirmar si la mancha reportada afecta el funcionamiento de la prenda?');

    // Conversation bubbles render admin message before the provider's reply.
    const bubbles = Array.from(container.querySelectorAll('.conversation-bubble'));
    expect(bubbles).toHaveLength(2);
    expect(bubbles[0].classList.contains('conversation-bubble--admin')).toBe(true);
    expect(bubbles[1].classList.contains('conversation-bubble--provider')).toBe(true);

    // Timeline events render oldest-first: submitted -> admin question -> provider response -> resolved.
    const actions = Array.from(container.querySelectorAll('.admin-timeline__action')).map((el) => el.textContent);
    expect(actions).toEqual([
      'Reporte recibido',
      'Un administrador pidió información',
      'Enviaste tu respuesta al administrador',
      'Reporte resuelto',
    ]);

    // Payload por rol: nunca se filtra el motivo/comentarios/identidad del reportante.
    expect(screen.queryByText(reportsSeed[1].comments!)).not.toBeInTheDocument();
    expect(screen.queryByText('MISLEADING_INFO')).not.toBeInTheDocument();

    // Already resolved: no "respond" CTA.
    expect(screen.queryByRole('link', { name: 'Responder al administrador' })).not.toBeInTheDocument();

    // i18n wiring on the aside <ProductCard> (product 101 has 2 images + a rating,
    // so this exercises the carousel arrows AND the rating aria-label, not just the alt text).
    expect(screen.getAllByAltText('Imagen del producto: Campera de esquí premium').length).toBeGreaterThan(0);
    expect(screen.getByRole('button', { name: 'Foto anterior' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Foto siguiente' })).toBeInTheDocument();
    expect(screen.getByLabelText('Calificación: 4,5 de 5')).toBeInTheDocument();

    // Conversation avatar glyphs are resolved via i18n, not hardcoded.
    const avatars = Array.from(container.querySelectorAll('.conversation-bubble__avatar')).map(
      (el) => el.textContent,
    );
    expect(avatars).toEqual(['A', 'YO']);
  });

  it('shows no "respond" CTA for a PENDING report with no admin question (report #1)', async () => {
    renderPage('/my-listings/products/104/reports');

    await screen.findByText('Reporte #1', { exact: false });
    expect(screen.queryByRole('link', { name: 'Responder al administrador' })).not.toBeInTheDocument();
    expect(screen.queryByText('Un administrador pidió información')).not.toBeInTheDocument();
  });

  it('shows no "respond" CTA for a REJECTED report (report #3)', async () => {
    renderPage('/my-listings/products/102/reports');

    await screen.findByText('Reporte #3', { exact: false });
    expect(screen.getByText('Rechazado')).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: 'Responder al administrador' })).not.toBeInTheDocument();
  });

  it('shows the "respond" CTA only under the 3 exact conditions: PENDING + adminQuestion + !providerResponse', async () => {
    const awaitingReport: ReportDto = {
      ...reportsSeed[0],
      id: 999,
      productId: 104,
      status: 'PENDING',
      hasAdminQuestion: true,
      hasProviderResponse: false,
      isAwaitingProviderResponse: true,
    };
    server.use(
      reportsHandler([awaitingReport]),
      conversationHandler(999, [
        { author: 'ADMIN', text: '¿Podés mandar una foto del estado actual?', createdAt: '2026-07-02T10:00:00' },
      ]),
    );

    renderPage('/my-listings/products/104/reports');

    const cta = await screen.findByRole('link', { name: 'Responder al administrador' });
    expect(cta).toHaveAttribute('href', '/my-listings/reports/999');
    expect(
      screen.getByText('Hay una pregunta del administrador pendiente. Tu respuesta acelera la resolución del reporte.'),
    ).toBeInTheDocument();
  });

  it('renders a 404 error page for a malformed productId', async () => {
    renderPage('/my-listings/products/not-a-number/reports');
    const errorPage = await screen.findByTestId('error-page');
    expect(errorPage).toHaveAttribute('data-code', '404');
  });

  it('keeps the page number in the URL', async () => {
    renderPage('/my-listings/products/101/reports?page=1');
    await screen.findByText('Campera de esquí premium');

    expect(screen.getByTestId('location-search').textContent).toBe('?page=1');
  });
});
