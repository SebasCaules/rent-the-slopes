// Tests de comportamiento para RequestLocationPage (S-F1.13, `04 V2 §8`):
// submit exitoso limpia el form y muestra el flash de éxito (`FeedbackModal`),
// el body enviado usa `city`/`region` (no `cityName`/`countryRegion`), mapeo
// de `400 ErrorDto[]` a los inputs `cityName`/`countryRegion` del form, y
// `409` duplicado (sin `field`) cae al mensaje general. Mismo patrón de
// wrappers que `routes/auth/ResetPasswordPage.test.tsx` (sin `AuthProvider`
// — esta pantalla no usa `useAuth()`).
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { RequestLocationPage } from './RequestLocationPage';
import i18n from '../../i18n';

function renderPage() {
  const queryClient = new QueryClient({ defaultOptions: { mutations: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={['/locations/request']}>
        <Routes>
          <Route path="/locations/request" element={<RequestLocationPage />} />
          <Route path="/products" element={<div data-testid="products-page">catalog</div>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

// Los labels de campos required llevan el asterisco + el sufijo sr-only
// "(obligatorio)" pegados al texto visible (`TextInput`, `requiredSrLabel`),
// así que el accessible name completo es "<label>(obligatorio)" — se
// matchea por prefijo con `^` (mismo patrón que `RegisterPage.test.tsx`).
function fillForm(city: string, region: string) {
  fireEvent.change(screen.getByLabelText(/^Ciudad \/ Localidad/), { target: { value: city } });
  fireEvent.change(screen.getByLabelText(/^Provincia/), { target: { value: region } });
}

beforeEach(async () => {
  await i18n.changeLanguage('es');
});

afterEach(() => {
  cleanup();
});

describe('RequestLocationPage', () => {
  it('submits city/region on POST /locations and shows the success flash with the form cleared', async () => {
    let capturedBody: unknown = null;
    server.use(
      http.post('*/api/locations', async ({ request }) => {
        capturedBody = await request.json();
        return HttpResponse.json({ id: 99, status: 'PENDING' }, { status: 201 });
      }),
    );

    renderPage();
    fillForm('Bariloche', 'Río Negro, Argentina');
    fireEvent.click(screen.getByRole('button', { name: 'Enviar solicitud' }));

    expect(await screen.findByText('Solicitud enviada')).toBeInTheDocument();
    expect(screen.getByText('Tu solicitud fue enviada. El administrador la revisará pronto.')).toBeInTheDocument();

    // Body enviado usa los nombres definitivos del contrato, no las etiquetas legacy del form.
    expect(capturedBody).toEqual({ city: 'Bariloche', region: 'Río Negro, Argentina' });

    // El form se limpia tras el éxito (sin navegar).
    expect(screen.getByLabelText(/^Ciudad \/ Localidad/)).toHaveValue('');
    expect(screen.getByLabelText(/^Provincia/)).toHaveValue('');
  });

  it('maps 400 ErrorDto[] to the cityName/countryRegion inputs by field name', async () => {
    server.use(
      http.post('*/api/locations', () =>
        HttpResponse.json(
          [
            { field: 'city', errorMessage: 'Este campo es obligatorio.', errorCode: 'NotBlank' },
            { field: 'region', errorMessage: 'El campo debe tener hasta 100 caracteres.', errorCode: 'Size' },
          ],
          { status: 400 },
        ),
      ),
    );

    renderPage();
    fillForm('Bariloche', 'Río Negro, Argentina');
    fireEvent.click(screen.getByRole('button', { name: 'Enviar solicitud' }));

    expect(await screen.findByText('Este campo es obligatorio.')).toBeInTheDocument();
    expect(screen.getByText('El campo debe tener hasta 100 caracteres.')).toBeInTheDocument();
    expect(screen.queryByText('Solicitud enviada')).not.toBeInTheDocument();
  });

  it('shows the localized general message on a 409 duplicate (no field)', async () => {
    server.use(
      http.post('*/api/locations', () =>
        HttpResponse.json(
          [{ errorMessage: 'Ya existe una ubicación con esos datos.', errorCode: 'LOCATION_CONFLICT' }],
          { status: 409 },
        ),
      ),
    );

    renderPage();
    fillForm('Bariloche', 'Río Negro, Argentina');
    fireEvent.click(screen.getByRole('button', { name: 'Enviar solicitud' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Ya existe una ubicación con esos datos.');
  });

  it('blocks submit client-side when a field is blank, without calling POST /locations', async () => {
    let called = false;
    server.use(
      http.post('*/api/locations', () => {
        called = true;
        return HttpResponse.json({ id: 1 }, { status: 201 });
      }),
    );

    renderPage();
    fillForm('', 'Río Negro, Argentina');
    fireEvent.click(screen.getByRole('button', { name: 'Enviar solicitud' }));

    expect(await screen.findByText('Este campo es obligatorio.')).toBeInTheDocument();
    expect(called).toBe(false);
  });

  it('navigates to /products via the cancel button', () => {
    renderPage();
    fireEvent.click(screen.getByRole('link', { name: 'Volver' }));
    expect(screen.getByTestId('products-page')).toBeInTheDocument();
  });
});
