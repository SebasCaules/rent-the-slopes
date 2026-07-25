// RentReviewPage.test.tsx — S-F2.4 done-test (`05 §S-F2.4`, `04 V4 §4`).
//
// The MSW server starts EMPTY (`test/setup.ts`) — every test defines its own handlers for
// every endpoint this screen touches (`GET /rents/:id`, `GET /products/:id`,
// `POST /rents/:id/reviews`). Plain JSON `POST /rents/:id/reviews` calls resolve fine through
// MSW under jsdom; only the binary `POST /images` upload does NOT (same limitation documented
// in `RentManagePage.test.tsx`: "a binary (File/Blob) body posted via axios never resolves
// under jsdom + msw/node in this environment"). Tests that exercise the 2-step photo upload
// stub `client.post` directly (branching on the target URL) instead of relying on MSW.
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { http, HttpResponse } from 'msw';
import { server } from '../../test/setup';
import { setLanguage } from '../../i18n';
import { AuthProvider } from '../../auth/AuthContext';
import * as tokenStore from '../../auth/tokenStore';
import { ToastProvider } from '../../components/ToastProvider';
import { client } from '../../api/client';
import { RentReviewPage } from './RentReviewPage';
import type { RentManageDto } from '../../api/queries/rentManage';

const RENT_ID = 55;
const RENTER_ID = 1;
const PROVIDER_ID = 2;
const PRODUCT_ID = 101;
const PRODUCT_TITLE = 'Campera de esquí premium';

const STAR_WORD: Record<number, string> = {
  1: 'Pésima',
  2: 'Mala',
  3: 'Regular',
  4: 'Buena',
  5: 'Excelente',
};

/**
 * The 5-star radio's accessible name is "Calificación Excelente" only for the topmost value
 * (the outer field `<label for="rating5">` concatenates with that one star's own label) — the
 * other four only carry their own per-star label. A regex keeps the lookup robust to that
 * without hardcoding the concatenated string (same helper as `StarRatingInput.test.tsx`).
 */
function byRatingWord(word: string): RegExp {
  return new RegExp(word);
}

function makeRent(overrides: Partial<RentManageDto> = {}): RentManageDto {
  return {
    id: RENT_ID,
    status: 'PAYMENT_ACCEPTED',
    renterId: RENTER_ID,
    providerId: PROVIDER_ID,
    productId: PRODUCT_ID,
    renterFullName: 'Renata Renter',
    renterEmail: 'renter@example.com',
    providerFullName: 'Pablo Provider',
    providerEmail: 'provider@example.com',
    dateFrom: '2026-08-01',
    dateTo: '2026-08-05',
    totalDays: 4,
    pricePerDay: 25,
    totalPrice: 100,
    currency: 'USD',
    paymentPreference: 'BOTH',
    canInitiateReturn: false,
    canReview: true,
    _links: {
      self: { href: `/api/rents/${RENT_ID}` },
      product: { href: `/api/products/${PRODUCT_ID}` },
    },
    ...overrides,
  };
}

function makeProduct(overrides: Record<string, unknown> = {}) {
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
    providerId: PROVIDER_ID,
    defaultPrice: { id: 1, priceFrom: '2020-01-01', priceTo: null, amount: 25, currency: 'USD' },
    effectivePrice: { id: 1, priceFrom: '2020-01-01', priceTo: null, amount: 25, currency: 'USD' },
    rating: 0,
    ratingCount: 0,
    imageIds: [],
    pickupSpots: [],
    _links: {
      self: { href: `/api/products/${PRODUCT_ID}` },
      provider: { href: `/api/users/${PROVIDER_ID}` },
      images: { href: `/api/products/${PRODUCT_ID}/images` },
      quote: { href: `/api/products/${PRODUCT_ID}/quote` },
      availability: { href: `/api/products/${PRODUCT_ID}/availability` },
    },
    ...overrides,
  };
}

function mockRent(rent: RentManageDto): void {
  server.use(http.get('*/api/rents/:id', () => HttpResponse.json(rent, { status: 200 })));
}

function mockProduct(overrides: Record<string, unknown> = {}): void {
  server.use(http.get('*/api/products/:id', () => HttpResponse.json(makeProduct(overrides), { status: 200 })));
}

/** Overrides `POST /rents/:id/reviews`, capturing the request body via `onBody`. */
function mockCreateReview(
  status: number,
  body: Record<string, unknown>[] | Record<string, unknown> | null,
  onBody?: (b: Record<string, unknown>) => void,
): void {
  server.use(
    http.post('*/api/rents/:id/reviews', async ({ request }) => {
      const parsed = (await request.json()) as Record<string, unknown>;
      onBody?.(parsed);
      return HttpResponse.json(body, { status });
    }),
  );
}

function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const encodedBody = btoa(JSON.stringify(payload));
  return `${header}.${encodedBody}.signature`;
}

function loginAs(userId: number, roles: string[] = ['ROLE_USER']): void {
  tokenStore.setAccess(makeToken({ sub: `user-${userId}@example.com`, uid: userId, roles }));
}

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <AuthProvider>
        <ToastProvider>
          <MemoryRouter initialEntries={[`/rents/${RENT_ID}/review`]}>
            <Routes>
              <Route path="/rents/:rentId" element={<div data-testid="rent-manage-page" />} />
              <Route path="/rents/:rentId/review" element={<RentReviewPage />} />
            </Routes>
          </MemoryRouter>
        </ToastProvider>
      </AuthProvider>
    </QueryClientProvider>,
  );
}

function pngFile(name: string): File {
  return new File(['x'], name, { type: 'image/png' });
}

beforeEach(() => {
  setLanguage('es');
  tokenStore.clear();
  // jsdom doesn't implement createObjectURL/revokeObjectURL — same stub as
  // `RentManagePage.test.tsx` / `hooks/useProductImageEditor.test.ts`.
  (URL as unknown as { createObjectURL: (f: File) => string }).createObjectURL = vi.fn(
    () => `blob:mock-${Math.random()}`,
  );
  (URL as unknown as { revokeObjectURL: (u: string) => void }).revokeObjectURL = vi.fn();
});

afterEach(() => {
  cleanup();
});

describe('RentReviewPage — eligibility guard', () => {
  it('renders the form when the renter is eligible (canReview: true)', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent({ canReview: true }));
    mockProduct();

    renderPage();

    expect(await screen.findByText('¿Cómo fue tu experiencia?')).toBeInTheDocument();
    expect(screen.queryByTestId('rent-manage-page')).not.toBeInTheDocument();
  });

  it('redirects to /rents/:rentId when the renter is not eligible (canReview: false)', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent({ canReview: false }));
    mockProduct();

    renderPage();

    expect(await screen.findByTestId('rent-manage-page')).toBeInTheDocument();
  });

  it('redirects the provider away even when canReview is true on the shared DTO', async () => {
    loginAs(PROVIDER_ID);
    mockRent(makeRent({ canReview: true }));
    mockProduct();

    renderPage();

    expect(await screen.findByTestId('rent-manage-page')).toBeInTheDocument();
  });

  it('shows the recipient strip with the provider name and product title', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent());
    mockProduct();

    renderPage();

    expect(await screen.findByText('Pablo Provider')).toBeInTheDocument();
    expect(await screen.findByText(PRODUCT_TITLE)).toBeInTheDocument();
  });
});

describe('RentReviewPage — star rating', () => {
  it.each([1, 2, 3, 4, 5])('selecting the %i-star option sets rating=%i on submit', async (value) => {
    loginAs(RENTER_ID);
    mockRent(makeRent());
    mockProduct();
    let capturedBody: Record<string, unknown> | undefined;
    mockCreateReview(201, null, (body) => {
      capturedBody = body;
    });

    renderPage();
    await screen.findByText('¿Cómo fue tu experiencia?');

    fireEvent.click(screen.getByRole('radio', { name: byRatingWord(STAR_WORD[value]) }));
    fireEvent.click(screen.getByRole('button', { name: 'Enviar reseña' }));

    await waitFor(() => expect(capturedBody?.rating).toBe(value));
  });
});

describe('RentReviewPage — comment validation', () => {
  it('rejects a comment over 500 characters client-side, without posting', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent());
    mockProduct();
    const postSpy = vi.spyOn(client, 'post');

    renderPage();
    await screen.findByText('¿Cómo fue tu experiencia?');

    fireEvent.click(screen.getByRole('radio', { name: byRatingWord('Excelente') }));
    fireEvent.change(screen.getByLabelText('Tu experiencia'), { target: { value: 'x'.repeat(501) } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar reseña' }));

    expect(await screen.findByText('El comentario no puede superar los 500 caracteres.')).toBeInTheDocument();
    expect(postSpy).not.toHaveBeenCalled();
    postSpy.mockRestore();
  });

  it('binds a server 400 on field=comment to the textarea', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent());
    mockProduct();
    mockCreateReview(400, [{ field: 'comment', errorMessage: 'El comentario contiene contenido no permitido.' }]);

    renderPage();
    await screen.findByText('¿Cómo fue tu experiencia?');

    fireEvent.click(screen.getByRole('radio', { name: byRatingWord('Excelente') }));
    fireEvent.change(screen.getByLabelText('Tu experiencia'), { target: { value: 'Todo bien' } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar reseña' }));

    expect(await screen.findByText('El comentario contiene contenido no permitido.')).toBeInTheDocument();
  });
});

describe('RentReviewPage — photo count guard', () => {
  it('rejects a 6th photo client-side (max 5)', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent());
    mockProduct();

    renderPage();
    await screen.findByText('¿Cómo fue tu experiencia?');

    const fileInput = document.querySelector('#review-images') as HTMLInputElement;
    const firstFive = [1, 2, 3, 4, 5].map((n) => pngFile(`photo${n}.png`));
    fireEvent.change(fileInput, { target: { files: firstFive } });

    expect(await screen.findAllByTitle(/photo[1-5]\.png/)).toHaveLength(5);

    fireEvent.change(fileInput, { target: { files: [pngFile('photo6.png')] } });

    expect(await screen.findByText('Podés subir un máximo de 5 imágenes.')).toBeInTheDocument();
    expect(document.querySelectorAll('.image-preview-card')).toHaveLength(5);
    expect(screen.queryByTitle('photo6.png')).not.toBeInTheDocument();
  });
});

describe('RentReviewPage — 2-step photo upload', () => {
  it('makes 0 POST /images calls before POST /rents/{id}/reviews when reviewImages=[]', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent());
    mockProduct();
    const postSpy = vi.spyOn(client, 'post').mockImplementation((async (url: string, body?: unknown) => {
      if (url === `/rents/${RENT_ID}/reviews`) {
        return { status: 201, data: null, headers: {}, statusText: 'Created', config: {} as never };
      }
      throw new Error(`unexpected POST ${url} with body ${JSON.stringify(body)}`);
    }) as typeof client.post);

    renderPage();
    await screen.findByText('¿Cómo fue tu experiencia?');

    fireEvent.click(screen.getByRole('radio', { name: byRatingWord('Excelente') }));
    fireEvent.click(screen.getByRole('button', { name: 'Enviar reseña' }));

    await waitFor(() => expect(postSpy).toHaveBeenCalledTimes(1));
    expect(postSpy.mock.calls[0][0]).toBe(`/rents/${RENT_ID}/reviews`);
    postSpy.mockRestore();
  });

  it('uploads each photo via POST /images before POST /rents/{id}/reviews with the resulting imageIds', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent());
    mockProduct();
    let nextImageId = 900;
    let capturedReviewBody: Record<string, unknown> | undefined;
    const postSpy = vi.spyOn(client, 'post').mockImplementation((async (url: string, body?: unknown) => {
      if (url === '/images') {
        const id = nextImageId++;
        return {
          status: 201,
          data: null,
          headers: { 'x-rent-slopes-resource-id': String(id) },
          statusText: 'Created',
          config: {} as never,
        };
      }
      if (url === `/rents/${RENT_ID}/reviews`) {
        capturedReviewBody = body as Record<string, unknown>;
        return { status: 201, data: null, headers: {}, statusText: 'Created', config: {} as never };
      }
      throw new Error(`unexpected POST ${url}`);
    }) as typeof client.post);

    renderPage();
    await screen.findByText('¿Cómo fue tu experiencia?');

    const fileInput = document.querySelector('#review-images') as HTMLInputElement;
    fireEvent.change(fileInput, { target: { files: [pngFile('slopes1.png'), pngFile('slopes2.png')] } });
    await screen.findAllByTitle(/slopes[12]\.png/);

    fireEvent.click(screen.getByRole('radio', { name: byRatingWord('Excelente') }));
    fireEvent.click(screen.getByRole('button', { name: 'Enviar reseña' }));

    await waitFor(() => expect(postSpy).toHaveBeenCalledTimes(3));
    expect(postSpy.mock.calls[0][0]).toBe('/images');
    expect(postSpy.mock.calls[1][0]).toBe('/images');
    expect(postSpy.mock.calls[2][0]).toBe(`/rents/${RENT_ID}/reviews`);
    expect(capturedReviewBody).toEqual({ rating: 5, imageIds: [900, 901] });
    postSpy.mockRestore();
  });
});

describe('RentReviewPage — success and conflict', () => {
  it('shows a success toast and navigates back to /rents/:rentId on 201', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent());
    mockProduct();
    mockCreateReview(201, null);

    renderPage();
    await screen.findByText('¿Cómo fue tu experiencia?');

    fireEvent.click(screen.getByRole('radio', { name: byRatingWord('Excelente') }));
    fireEvent.click(screen.getByRole('button', { name: 'Enviar reseña' }));

    expect(await screen.findByTestId('rent-manage-page')).toBeInTheDocument();
    expect(await screen.findByText('¡Reseña publicada!')).toBeInTheDocument();
  });

  it('shows the conflict message on a 409 (AlreadyReviewed) with no server message', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent());
    mockProduct();
    mockCreateReview(409, []);

    renderPage();
    await screen.findByText('¿Cómo fue tu experiencia?');

    fireEvent.click(screen.getByRole('radio', { name: byRatingWord('Excelente') }));
    fireEvent.click(screen.getByRole('button', { name: 'Enviar reseña' }));

    expect(await screen.findByText('Ya enviaste una reseña para esta reserva.')).toBeInTheDocument();
  });
});
