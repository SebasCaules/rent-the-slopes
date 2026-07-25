// LandingPage.test.tsx — S-F1.1 done-test (`05 §S-F1.1`).
//
// `setLanguage('es')` fuerza el idioma en cada test (mismo patrón que
// `AdminUsersPage.test.tsx`): sin esto, el idioma inicial depende de
// `navigator.language` (en jsdom es `en-US`), lo que haría el test
// dependiente del entorno.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import i18n, { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { locationHandlers, resetMockData } from '../../test/msw/handlers';
import { LandingPage } from './LandingPage';

function t(key: string, options?: Record<string, unknown>): string {
  return i18n.t(key, { ns: 'landing', ...options });
}

function ProductsPageProbe() {
  const location = useLocation();
  const navigate = useNavigate();
  return (
    <div data-testid="products-page">
      Catálogo — <span data-testid="products-page-search">{location.search}</span>
      {/* Test-only probe control (not app UI) — drives a real browser-back
          navigation via history so the regression test below can revisit the
          same landing history entry. */}
      <button type="button" onClick={() => navigate(-1)}>
        go back
      </button>
    </div>
  );
}

function renderPage(options: { state?: { verifySuccess?: boolean } } = {}) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[{ pathname: '/', state: options.state }]}>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/products" element={<ProductsPageProbe />} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  setLanguage('es');
  resetMockData();
  server.use(...locationHandlers);
});

afterEach(() => {
  cleanup();
});

describe('LandingPage', () => {
  it('renders one LocationCard per featured location, each linking to its catalog', async () => {
    renderPage();

    // Fixture seed: Bariloche (slug bariloche) + Ushuaia (slug ushuaia) are the only featured locations.
    const links = await screen.findAllByRole('link', { name: t('locations.cta') });
    expect(links).toHaveLength(2);
    expect(links[0]).toHaveAttribute('href', '/products?location=bariloche');
    expect(links[1]).toHaveAttribute('href', '/products?location=ushuaia');

    expect(screen.getByRole('heading', { name: 'Bariloche' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Ushuaia' })).toBeInTheDocument();
  });

  it('aggregates featured locations across every page of the Link header, not just the first', async () => {
    const pageOneLocation = {
      id: 301,
      city: 'Ciudad Página Uno',
      region: 'Región Uno',
      status: 'ACTIVE',
      slug: 'ciudad-pagina-uno',
      featured: true,
      requesterId: null,
      requestedAt: '2025-01-10T00:00:00',
      _links: { self: { href: '/api/locations/301' } },
    };
    const pageTwoLocation = {
      id: 302,
      city: 'Ciudad Página Dos',
      region: 'Región Dos',
      status: 'ACTIVE',
      slug: 'ciudad-pagina-dos',
      featured: true,
      requesterId: null,
      requestedAt: '2025-01-10T00:00:00',
      _links: { self: { href: '/api/locations/302' } },
    };

    server.use(
      http.get('*/api/locations', ({ request }) => {
        const page = new URL(request.url).searchParams.get('page') ?? '1';
        if (page === '1') {
          return HttpResponse.json([pageOneLocation], {
            status: 200,
            headers: {
              Link: '</api/locations?featured=true&page=2>; rel="next"',
              'X-Total-Count': '2',
            },
          });
        }
        return HttpResponse.json([pageTwoLocation], {
          status: 200,
          headers: { Link: '', 'X-Total-Count': '2' },
        });
      }),
    );

    renderPage();

    const links = await screen.findAllByRole('link', { name: t('locations.cta') });
    expect(links).toHaveLength(2);
    expect(links[0]).toHaveAttribute('href', '/products?location=ciudad-pagina-uno');
    expect(links[1]).toHaveAttribute('href', '/products?location=ciudad-pagina-dos');
    expect(screen.getByRole('heading', { name: 'Ciudad Página Uno' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Ciudad Página Dos' })).toBeInTheDocument();
  });

  it('resolves the location image via the static slug→asset map, and falls back to the Bariloche image for an unrecognized slug', async () => {
    server.use(
      http.get('*/api/locations', () =>
        HttpResponse.json(
          [
            {
              id: 99,
              city: 'Termas de Chillán',
              region: 'Ñuble',
              status: 'ACTIVE',
              slug: 'termas-de-chillan',
              featured: true,
              requesterId: null,
              requestedAt: '2025-01-10T00:00:00',
              _links: { self: { href: '/api/locations/99' } },
            },
          ],
          { status: 200, headers: { Link: '', 'X-Total-Count': '1' } },
        ),
      ),
    );

    renderPage();

    const image = await screen.findByRole('img', { name: 'Termas de Chillán' });
    expect(image).toHaveAttribute('src', expect.stringContaining('/assets/images/locations/bariloche.jpg'));
  });

  it('shows the verify-success modal only when navigated with location.state.verifySuccess', async () => {
    renderPage({ state: { verifySuccess: true } });

    expect(await screen.findByText(t('verifySuccess.title'))).toBeInTheDocument();
  });

  it('does not show the verify-success modal on a plain mount of "/" (e.g. a reload without the flag)', async () => {
    renderPage();

    // Give any async render a chance to settle before asserting absence.
    await screen.findByRole('heading', { name: t('locations.title') });
    expect(screen.queryByText(t('verifySuccess.title'))).not.toBeInTheDocument();
  });

  it('dismissing the verify-success modal hides it', async () => {
    renderPage({ state: { verifySuccess: true } });

    const title = await screen.findByText(t('verifySuccess.title'));
    expect(title).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: t('verifySuccess.cta') }));

    expect(screen.queryByText(t('verifySuccess.title'))).not.toBeInTheDocument();
  });

  it('does not reopen a dismissed verify-success modal when the browser navigates back to the same landing history entry', async () => {
    renderPage({ state: { verifySuccess: true } });

    // 1. Modal opens on the initial mount (flag came in via location.state).
    const title = await screen.findByText(t('verifySuccess.title'));
    expect(title).toBeInTheDocument();

    // 2. Dismissed by the user.
    fireEvent.click(screen.getByRole('button', { name: t('verifySuccess.cta') }));
    expect(screen.queryByText(t('verifySuccess.title'))).not.toBeInTheDocument();

    // 3. Navigate away (pushes a new history entry on top of the landing one,
    // whose `location.state` was already cleared by the mount effect).
    fireEvent.click(screen.getByRole('button', { name: t('search.button') }));
    await screen.findByTestId('products-page');

    // 4. Browser back — revisits the SAME landing history entry.
    fireEvent.click(screen.getByRole('button', { name: 'go back' }));

    // The flag must not resurrect: the modal stays closed.
    await screen.findByRole('heading', { name: t('locations.title') });
    expect(screen.queryByText(t('verifySuccess.title'))).not.toBeInTheDocument();
  });

  it('submitting the search bar navigates to /products?search=<value>', async () => {
    renderPage();
    await screen.findByRole('heading', { name: t('locations.title') });

    fireEvent.change(screen.getByPlaceholderText(t('search.placeholder')), {
      target: { value: 'tabla de snowboard' },
    });
    fireEvent.click(screen.getByRole('button', { name: t('search.button') }));

    expect(await screen.findByTestId('products-page')).toBeInTheDocument();
    expect(screen.getByTestId('products-page-search')).toHaveTextContent(
      `?search=${encodeURIComponent('tabla de snowboard')}`,
    );
  });

  it('submitting the search bar with an empty query navigates to /products without a search param', async () => {
    renderPage();
    await screen.findByRole('heading', { name: t('locations.title') });

    fireEvent.click(screen.getByRole('button', { name: t('search.button') }));

    expect(await screen.findByTestId('products-page')).toBeInTheDocument();
    expect(screen.getByTestId('products-page-search').textContent).toBe('');
  });
});
