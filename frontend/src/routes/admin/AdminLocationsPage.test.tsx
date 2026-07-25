// AdminLocationsPage.test.tsx — S-F3.6 done-test (`05 §S-F3.6`).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { setLanguage } from '../../i18n';
import { server } from '../../test/setup';
import { locationHandlers, resetMockData } from '../../test/msw/handlers';
import { ToastProvider } from '../../components/ToastProvider';
import { AdminLocationsPage } from './AdminLocationsPage';

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={['/admin/locations']}>
          <Routes>
            <Route path="/admin/locations" element={<AdminLocationsPage />} />
          </Routes>
        </MemoryRouter>
      </ToastProvider>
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

describe('AdminLocationsPage', () => {
  it('keeps a slug validation error scoped to the row that failed, leaving the other pending row untouched', async () => {
    server.use(
      http.get('*/api/locations', ({ request }) => {
        const url = new URL(request.url);
        if (url.searchParams.get('status') === 'PENDING') {
          return HttpResponse.json(
            [
              {
                id: 10,
                city: 'Las Leñas',
                region: 'Mendoza',
                status: 'PENDING',
                slug: null,
                featured: false,
                requesterId: 1,
                requestedAt: '2026-07-10T11:00:00',
                _links: { self: { href: '/api/locations/10' }, requester: { href: '/api/users/1' } },
              },
              {
                id: 11,
                city: 'Cerro Catedral',
                region: 'Río Negro',
                status: 'PENDING',
                slug: null,
                featured: false,
                requesterId: 2,
                requestedAt: '2026-07-11T09:00:00',
                _links: { self: { href: '/api/locations/11' }, requester: { href: '/api/users/2' } },
              },
            ],
            { status: 200 },
          );
        }
        return HttpResponse.json([], { status: 200 });
      }),
      http.patch('*/api/locations/:id', async ({ params }) => {
        const id = Number(params.id);
        if (id === 10) {
          return HttpResponse.json([{ field: 'slug', errorMessage: 'Formato de slug inválido.' }], { status: 400 });
        }
        return HttpResponse.json({ id, status: 'ACTIVE' }, { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText('Las Leñas');
    await screen.findByText('Cerro Catedral');

    const rowA = screen.getByText('Las Leñas').closest('tr')!;
    const rowB = screen.getByText('Cerro Catedral').closest('tr')!;

    fireEvent.change(within(rowA).getByLabelText('Slug'), { target: { value: 'Invalid Slug!' } });
    fireEvent.click(within(rowA).getByRole('button', { name: 'Aprobar' }));

    await within(rowA).findByText('Formato de slug inválido.');
    // Row B never saw the request, never got the error, and its own draft is untouched.
    expect(within(rowB).queryByText('Formato de slug inválido.')).not.toBeInTheDocument();
    expect(within(rowB).getByLabelText('Slug')).toHaveValue('');
  });

  it('dispatches the reject PATCH immediately with no confirmation dialog', async () => {
    let patchBody: unknown = null;
    server.use(
      http.patch('*/api/locations/:id', async ({ request }) => {
        patchBody = await request.json();
        return HttpResponse.json({ id: 3, status: 'REJECTED' }, { status: 200 });
      }),
    );

    renderPage();
    await screen.findByText('Las Leñas');

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Rechazar' }));

    await waitFor(() => {
      expect(patchBody).toEqual({ status: 'REJECTED' });
    });
    // Direct submit — no modal ever appears, before or after the request resolves.
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    await screen.findByText('Solicitud rechazada.');
  });

  it('gates the create-location submit on client-side validation, then submits the contract field names', async () => {
    let postBody: unknown = null;
    server.use(
      http.post('*/api/locations', async ({ request }) => {
        postBody = await request.json();
        return new HttpResponse(null, { status: 201, headers: { Location: '/api/locations/99' } });
      }),
    );

    renderPage();
    await screen.findByText('Las Leñas');

    const submitButton = screen.getByRole('button', { name: 'Crear' });
    expect(submitButton).toBeDisabled();

    fireEvent.change(screen.getByLabelText('Ciudad / Localidad'), {
      target: { value: 'San Martín de los Andes' },
    });
    fireEvent.change(screen.getByLabelText('Provincia'), { target: { value: 'Neuquén' } });
    // Invalid slug format (uppercase + space) keeps submit disabled.
    fireEvent.change(screen.getByLabelText('Slug', { selector: '#createLocationSlug' }), {
      target: { value: 'San Martin!' },
    });
    expect(submitButton).toBeDisabled();

    fireEvent.change(screen.getByLabelText('Slug', { selector: '#createLocationSlug' }), {
      target: { value: 'san-martin' },
    });
    expect(submitButton).not.toBeDisabled();

    fireEvent.click(submitButton);

    await waitFor(() => {
      expect(postBody).toEqual({
        city: 'San Martín de los Andes',
        region: 'Neuquén',
        slug: 'san-martin',
        status: 'ACTIVE',
      });
    });
    await screen.findByText('Ubicación creada.');
  });

  it('shows a conflict toast instead of a field error when the PATCH 409s', async () => {
    server.use(
      http.patch('*/api/locations/:id', () =>
        HttpResponse.json([{ errorMessage: 'La ubicación ya no está pendiente.' }], { status: 409 }),
      ),
    );

    renderPage();
    await screen.findByText('Las Leñas');

    fireEvent.click(screen.getByRole('button', { name: 'Rechazar' }));

    await screen.findByText('La ubicación ya no está pendiente.');
  });
});
