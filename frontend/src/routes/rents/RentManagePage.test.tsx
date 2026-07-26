// RentManagePage.test.tsx — S-F2.3 done-test (`05 §S-F2.3`).
//
// The MSW server starts EMPTY (`test/setup.ts`) — every test defines its own handlers for
// every endpoint this screen touches (`GET /rents/:id`, `PATCH /rents/:id`, `GET /products/:id`).
// `GET /rents/:id`/`PATCH /rents/:id` are overridden per test with the full `RentManageDto`
// shape (`api/queries/rentManage.ts`) — the shared base handler in `test/msw/handlers.ts` only
// knows the raw dashboard `RentDto` fixture shape, not this one.
//
// `POST /images` (payment-proof upload) is NOT routed through MSW: a binary (`File`/`Blob`) body
// posted via axios never resolves under jsdom + `msw/node` in this environment (reproduced
// independently of this screen — any `client.post(url, <binary>)` hangs, regardless of the target
// path or headers). Every other request in this file goes through real MSW handlers; only this
// one call is stubbed with `vi.spyOn(client, 'post')` (this page's only `client.post` call),
// matching the pattern encouraged by `test/msw/handlers.ts`'s own docstring ("override a single
// endpoint... without touching the rest") one level down the stack.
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
import { RentManagePage } from './RentManagePage';
import type { RentManageDto } from '../../api/queries/rentManage';

const RENT_ID = 55;
const RENTER_ID = 1;
const PROVIDER_ID = 2;
const PRODUCT_ID = 101;
const PRODUCT_TITLE = 'Campera de esquí premium';

function makeRent(overrides: Partial<RentManageDto> = {}): RentManageDto {
  return {
    id: RENT_ID,
    status: 'PENDING',
    renterId: RENTER_ID,
    providerId: PROVIDER_ID,
    productId: PRODUCT_ID,
    renterFullName: 'Renata Renter',
    renterEmail: 'renter@example.com',
    providerFullName: 'Pablo Provider',
    providerEmail: 'provider@example.com',
    providerAddress: 'Av. Siempreviva 742',
    providerCbu: '0000003100010000000001',
    from: '2026-08-01',
    to: '2026-08-05',
    totalDays: 4,
    pricePerDay: 25,
    totalPrice: 100,
    currency: 'USD',
    paymentPreference: 'BOTH',
    canInitiateReturn: false,
    canReview: false,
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
    imageIds: [9101],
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

/** Overrides PATCH to merge the request body into `base` and return it — captures the body via `onBody`. */
function mockPatchRent(base: RentManageDto, onBody?: (body: Record<string, unknown>) => void): void {
  server.use(
    http.patch('*/api/rents/:id', async ({ request }) => {
      const body = (await request.json()) as Record<string, unknown>;
      onBody?.(body);
      return HttpResponse.json({ ...base, ...body }, { status: 200 });
    }),
  );
}

function mockPatchRentConflict(message: string): void {
  server.use(
    http.patch('*/api/rents/:id', () =>
      HttpResponse.json([{ errorMessage: message, errorCode: 'INVALID_RENT_STATE' }], { status: 409 }),
    ),
  );
}

function mockProduct(overrides: Record<string, unknown> = {}): void {
  server.use(http.get('*/api/products/:id', () => HttpResponse.json(makeProduct(overrides), { status: 200 })));
}

function makeToken(payload: Record<string, unknown>): string {
  const header = btoa(JSON.stringify({ alg: 'none', typ: 'JWT' }));
  const body = btoa(JSON.stringify(payload));
  return `${header}.${body}.signature`;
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
          <MemoryRouter initialEntries={[`/rents/${RENT_ID}`]}>
            <Routes>
              <Route path="/rents/:rentId" element={<RentManagePage />} />
              <Route path="/rents/:rentId/review" element={<div data-testid="review-page" />} />
            </Routes>
          </MemoryRouter>
        </ToastProvider>
      </AuthProvider>
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  setLanguage('es');
  tokenStore.clear();
  // jsdom doesn't implement createObjectURL/revokeObjectURL — same stub as
  // `hooks/useProductImageEditor.test.ts` / `routes/publish/PublishPage.test.tsx`.
  (URL as unknown as { createObjectURL: (f: File) => string }).createObjectURL = vi.fn(
    () => `blob:mock-${Math.random()}`,
  );
  (URL as unknown as { revokeObjectURL: (u: string) => void }).revokeObjectURL = vi.fn();
});

afterEach(() => {
  cleanup();
});

describe('RentManagePage — action matrix by role x status', () => {
  it('provider viewing a PENDING rent sees Aceptar/Rechazar', async () => {
    loginAs(PROVIDER_ID);
    mockRent(makeRent({ status: 'PENDING' }));
    mockProduct();

    renderPage();

    expect(await screen.findByRole('button', { name: 'Aceptar reserva' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Rechazar' })).toBeInTheDocument();
  });

  it('renter viewing an APPROVED (bank transfer) rent sees the initiate-payment action', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent({ status: 'APPROVED', paymentPreference: 'BANK_TRANSFER' }));
    mockProduct();

    renderPage();

    expect(await screen.findByText('Confirmar pago')).toBeInTheDocument();
  });

  it('provider PAYMENT_PENDING sees accept-payment; confirming it PATCHes {status: PAYMENT_ACCEPTED}', async () => {
    loginAs(PROVIDER_ID);
    const rent = makeRent({ status: 'PAYMENT_PENDING', paymentMethod: 'UPLOAD', paymentImageId: 9999 });
    mockRent(rent);
    mockProduct();
    let capturedBody: Record<string, unknown> | undefined;
    mockPatchRent(rent, (body) => {
      capturedBody = body;
    });

    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: 'Aceptar pago' }));
    fireEvent.click(screen.getByRole('button', { name: 'Sí, confirmar pago' }));

    await waitFor(() => expect(capturedBody).toEqual({ status: 'PAYMENT_ACCEPTED' }));
  });

  it('RETURNED shows the confirmed-return state, never "Reserva cancelada" (fix A-01)', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent({ status: 'RETURNED' }));
    mockProduct();

    renderPage();

    expect(await screen.findByText('Devolución confirmada')).toBeInTheDocument();
    expect(screen.queryByText('Reserva cancelada')).not.toBeInTheDocument();
  });

  it('RETURN_LATE shows the late-return state, never "Reserva cancelada" (fix A-01)', async () => {
    loginAs(PROVIDER_ID);
    mockRent(makeRent({ status: 'RETURN_LATE' }));
    mockProduct();

    renderPage();

    expect(await screen.findByText('Devolución tardía')).toBeInTheDocument();
    expect(screen.queryByText('Reserva cancelada')).not.toBeInTheDocument();
  });

  it('CANCELLED still shows the cancelled state', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent({ status: 'CANCELLED' }));
    mockProduct();

    renderPage();

    expect(await screen.findByText('Reserva cancelada')).toBeInTheDocument();
  });
});

describe('RentManagePage — payment proof (2-step)', () => {
  it('uploads the proof via POST /images before PATCHing {status: PAYMENT_PENDING, paymentImageId}', async () => {
    loginAs(RENTER_ID);
    const rent = makeRent({ status: 'APPROVED', paymentPreference: 'BANK_TRANSFER' });
    mockRent(rent);
    mockProduct();
    let capturedBody: Record<string, unknown> | undefined;
    mockPatchRent(rent, (body) => {
      capturedBody = body;
    });
    const postSpy = vi.spyOn(client, 'post').mockResolvedValue({
      status: 201,
      data: null,
      headers: { 'x-rent-slopes-resource-id': '777' },
      statusText: 'Created',
      config: {} as never,
    });

    renderPage();
    await screen.findByText('Confirmar pago');

    const fileInput = document.querySelector('#payment-proof-upload') as HTMLInputElement;
    const file = new File(['x'], 'proof.png', { type: 'image/png' });
    fireEvent.change(fileInput, { target: { files: [file] } });

    fireEvent.click(screen.getByRole('button', { name: 'Confirmar pago' }));

    await waitFor(() => expect(postSpy).toHaveBeenCalled());
    expect(postSpy.mock.calls[0][0]).toBe('/images');
    expect(postSpy.mock.calls[0][1]).toBeInstanceOf(File);
    await waitFor(() =>
      expect(capturedBody).toEqual({ paymentMethod: 'UPLOAD', paymentImageId: 777, status: 'PAYMENT_PENDING' }),
    );

    postSpy.mockRestore();
  });
});

describe('RentManagePage — 409 conflicts', () => {
  it('a 409 on a PATCH shows the state-conflict toast and does not crash', async () => {
    loginAs(PROVIDER_ID);
    mockRent(makeRent({ status: 'APPROVED' }));
    mockProduct();
    mockPatchRentConflict('Esta acción ya no está disponible para el estado actual de la reserva.');

    renderPage();

    fireEvent.click(await screen.findByRole('button', { name: 'Cancelar reserva' }));
    fireEvent.click(screen.getByRole('button', { name: 'Sí, cancelar' }));

    expect(
      await screen.findByText('Esta acción ya no está disponible para el estado actual de la reserva.'),
    ).toBeInTheDocument();
  });
});

describe('RentManagePage — i18n wiring (S-F2.3 fix)', () => {
  it('translates the selected-pickup-spot heading via i18n instead of falling back to the hardcoded Spanish default', async () => {
    setLanguage('en');
    loginAs(RENTER_ID);
    mockRent(
      makeRent({
        status: 'APPROVED',
        paymentPreference: 'BANK_TRANSFER',
        selectedPickupSpot: { description: 'Main warehouse' },
      }),
    );
    mockProduct();

    renderPage();

    expect(await screen.findByText('Chosen pickup spot')).toBeInTheDocument();
    expect(screen.queryByText('Punto de retiro elegido')).not.toBeInTheDocument();
  });

  it('translates the review photo alt text via i18n instead of falling back to the hardcoded Spanish default, and wires a working lightbox', async () => {
    setLanguage('en');
    loginAs(RENTER_ID);
    mockRent(
      makeRent({
        status: 'PAYMENT_ACCEPTED',
        canReview: false,
        _links: {
          self: { href: `/api/rents/${RENT_ID}` },
          product: { href: `/api/products/${PRODUCT_ID}` },
          review: { href: '/api/reviews/9' },
        },
      }),
    );
    mockProduct();
    server.use(
      http.get('*/api/reviews/9', () =>
        HttpResponse.json(
          {
            id: 9,
            rentId: RENT_ID,
            productId: PRODUCT_ID,
            reviewerId: RENTER_ID,
            rating: 5,
            comment: 'Great product',
            createdAt: '2026-08-06T10:00:00',
            photoIds: [501, 502],
          },
          { status: 200 },
        ),
      ),
    );

    renderPage();
    await screen.findByText('Great product');

    const photoButtons = await screen.findAllByRole('button', { name: 'Photo from this review' });
    expect(photoButtons).toHaveLength(2);
    expect(screen.queryByRole('button', { name: 'Foto de la reseña' })).not.toBeInTheDocument();

    // Lightbox mounted but not open yet (Lightbox toggles a CSS class rather than unmounting).
    expect(document.querySelector('.lightbox-overlay--visible')).toBeNull();

    fireEvent.click(photoButtons[0]);

    expect(document.querySelector('.lightbox-overlay--visible')).not.toBeNull();
    const expandedImg = await screen.findByAltText('Expanded review photo');
    expect(expandedImg).toHaveAttribute('src', '/api/images/501');

    fireEvent.click(screen.getByRole('button', { name: 'Next' }));
    expect(await screen.findByAltText('Expanded review photo')).toHaveAttribute('src', '/api/images/502');

    fireEvent.click(screen.getByRole('button', { name: 'Close' }));
    expect(document.querySelector('.lightbox-overlay--visible')).toBeNull();
  });
});

describe('RentManagePage — review section', () => {
  it('shows a "leave a review" CTA when the rent is finished and canReview is true', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent({ status: 'PAYMENT_ACCEPTED', canReview: true, canInitiateReturn: false }));
    mockProduct();

    renderPage();

    const ctas = await screen.findAllByText('Dejar reseña');
    expect(ctas.length).toBeGreaterThan(0);
  });

  it('DS-08: the finalized banner uses .rent-finalized (not a second <h1>) and the page keeps exactly one <h1>', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent({ status: 'PAYMENT_ACCEPTED', canReview: true, canInitiateReturn: false }));
    mockProduct();

    renderPage();

    await screen.findAllByText('Dejar reseña');
    expect(document.querySelector('.rent-finalized')).not.toBeNull();
    expect(document.querySelectorAll('h1').length).toBe(1);
  });

  it('DS-08: the review section renders .rent-review with the heading wired via aria-labelledby', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent({ status: 'PAYMENT_ACCEPTED', canReview: false, canInitiateReturn: false }));
    mockProduct();

    renderPage();

    await screen.findByText('Reseña de esta reserva');

    const section = document.querySelector('.rent-review');
    expect(section).not.toBeNull();
    const heading = section?.querySelector('#rentReviewTitle');
    expect(heading).not.toBeNull();
    expect(section).toHaveAttribute('aria-labelledby', 'rentReviewTitle');
  });

  it('DS-08: the hero title carries .rent-manage__title', async () => {
    loginAs(RENTER_ID);
    mockRent(makeRent({ status: 'PENDING' }));
    mockProduct();

    renderPage();

    await screen.findByText('Renata Renter');
    expect(document.querySelector('h1.rent-manage__title')).not.toBeNull();
  });

  it('renders the ReviewCard when _links.review is present, without a review CTA', async () => {
    loginAs(RENTER_ID);
    mockRent(
      makeRent({
        status: 'PAYMENT_ACCEPTED',
        canReview: false,
        _links: {
          self: { href: `/api/rents/${RENT_ID}` },
          product: { href: `/api/products/${PRODUCT_ID}` },
          review: { href: '/api/reviews/9' },
        },
      }),
    );
    mockProduct();
    server.use(
      http.get('*/api/reviews/9', () =>
        HttpResponse.json(
          {
            id: 9,
            rentId: RENT_ID,
            productId: PRODUCT_ID,
            reviewerId: RENTER_ID,
            rating: 5,
            comment: 'Excelente producto',
            createdAt: '2026-08-06T10:00:00',
            photoIds: [],
          },
          { status: 200 },
        ),
      ),
    );

    renderPage();

    expect(await screen.findByText('Excelente producto')).toBeInTheDocument();
  });

  function mockReviewWithoutReply(): void {
    server.use(
      http.get('*/api/reviews/9', () =>
        HttpResponse.json(
          {
            id: 9,
            rentId: RENT_ID,
            productId: PRODUCT_ID,
            reviewerId: RENTER_ID,
            rating: 5,
            comment: 'Excelente producto',
            createdAt: '2026-08-06T10:00:00',
            photoIds: [],
          },
          { status: 200 },
        ),
      ),
    );
  }

  const rentWithReviewLink = makeRent({
    status: 'PAYMENT_ACCEPTED',
    canReview: false,
    _links: {
      self: { href: `/api/rents/${RENT_ID}` },
      product: { href: `/api/products/${PRODUCT_ID}` },
      review: { href: '/api/reviews/9' },
    },
  });

  it('provider sees the reply form when the review has no reply yet, and submitting PATCHes /reviews/{id} {reply}', async () => {
    loginAs(PROVIDER_ID);
    mockRent(rentWithReviewLink);
    mockProduct();
    mockReviewWithoutReply();
    let capturedBody: Record<string, unknown> | undefined;
    server.use(
      http.patch('*/api/reviews/9', async ({ request }) => {
        capturedBody = (await request.json()) as Record<string, unknown>;
        return HttpResponse.json(
          {
            id: 9,
            rentId: RENT_ID,
            productId: PRODUCT_ID,
            reviewerId: RENTER_ID,
            rating: 5,
            comment: 'Excelente producto',
            createdAt: '2026-08-06T10:00:00',
            photoIds: [],
            ...capturedBody,
          },
          { status: 200 },
        );
      }),
    );

    renderPage();
    await screen.findByText('Excelente producto');

    const textarea = document.querySelector('#review-reply') as HTMLTextAreaElement;
    fireEvent.change(textarea, { target: { value: 'Gracias por tu reseña!' } });
    fireEvent.click(screen.getByRole('button', { name: 'Responder' }));

    await waitFor(() => expect(capturedBody).toEqual({ reply: 'Gracias por tu reseña!' }));
    expect(await screen.findByText('Respuesta publicada')).toBeInTheDocument();
  });

  it('renter does not see the reply form (only the provider replies)', async () => {
    loginAs(RENTER_ID);
    mockRent(rentWithReviewLink);
    mockProduct();
    mockReviewWithoutReply();

    renderPage();
    await screen.findByText('Excelente producto');

    expect(document.querySelector('#review-reply')).not.toBeInTheDocument();
  });

  it('provider does not see the reply form once the review already has a reply', async () => {
    loginAs(PROVIDER_ID);
    mockRent(rentWithReviewLink);
    mockProduct();
    server.use(
      http.get('*/api/reviews/9', () =>
        HttpResponse.json(
          {
            id: 9,
            rentId: RENT_ID,
            productId: PRODUCT_ID,
            reviewerId: RENTER_ID,
            rating: 5,
            comment: 'Excelente producto',
            createdAt: '2026-08-06T10:00:00',
            reply: 'Gracias por elegirnos!',
            replyCreatedAt: '2026-08-07T09:00:00',
            photoIds: [],
          },
          { status: 200 },
        ),
      ),
    );

    renderPage();
    await screen.findByText('Excelente producto');

    expect(await screen.findByText('Gracias por elegirnos!')).toBeInTheDocument();
    expect(document.querySelector('#review-reply')).not.toBeInTheDocument();
  });
});
