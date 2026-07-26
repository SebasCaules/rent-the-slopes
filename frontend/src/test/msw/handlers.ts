/**
 * Base MSW v2 handlers for Rent The Slopes, one group per resource tag from
 * `0_Plans/rest-migration/swagger-ui/openapi.yaml`. Built on top of the
 * fixtures in `./fixtures.ts`.
 *
 * Design:
 * - Every handler matches "star-slash-api/..." (msw's origin-agnostic wildcard) so it
 *   works regardless of the axios `baseURL` configured elsewhere (relative
 *   `/api/...` or absolute `http://localhost:8080/api`).
 * - Each resource keeps its own in-memory array (`usersDb`, `productsDb`,
 *   ...), cloned from the seed fixtures at module load. POST/PATCH/DELETE
 *   mutate that array so a GET right after reflects the change within the
 *   same test file. Call `resetMockData()` (e.g. from `beforeEach`) to
 *   restore the exact seed snapshot between tests.
 * - Every group is exported individually (`authHandlers`, `userHandlers`,
 *   ...) so a test can compose only what it needs, or override a single
 *   endpoint with server.use(http.get('star-slash-api/products/:id', ...)) without
 *   touching the rest.
 * - Auth: `POST /auth` always returns 200 + rotated `X-Access-Token` /
 *   `X-Refresh-Token` headers, for both Basic (login/redemption) and Bearer
 *   (refresh, N0-5) — tests that need the 400/401/410 branches override this
 *   handler explicitly.
 *
 * setup.ts (owned by another step) is expected to do:
 *   export const server = setupServer(...handlers);
 */

import { http, HttpResponse } from 'msw';
import {
  adminActions as adminActionsSeed,
  locations as locationsSeed,
  paginationHeaders,
  pickupSpots as pickupSpotsSeed,
  products as productsSeed,
  rents as rentsSeed,
  reportConversations as reportConversationsSeed,
  reports as reportsSeed,
  reviews as reviewsSeed,
  users as usersSeed,
} from './fixtures';
import type {
  AdminActionDto,
  ConversationMessageDto,
  LocationDto,
  PickupSpotDto,
  ProductDto,
  RentDto,
  ReportDto,
  ReportResolution,
  ReviewDto,
  UserDto,
} from './fixtures';

// ---------------------------------------------------------------------------
// In-memory mutable "database", seeded from the fixtures
// ---------------------------------------------------------------------------

function clone<T>(value: T): T {
  return structuredClone(value);
}

function maxId(items: { id: number }[]): number {
  return items.reduce((max, item) => Math.max(max, item.id), 0);
}

let usersDb: UserDto[] = clone(usersSeed);
let productsDb: ProductDto[] = clone(productsSeed);
let rentsDb: RentDto[] = clone(rentsSeed);
let reviewsDb: ReviewDto[] = clone(reviewsSeed);
let reportsDb: ReportDto[] = clone(reportsSeed);
let reportConversationsDb: Record<number, ConversationMessageDto[]> = clone(reportConversationsSeed);
let locationsDb: LocationDto[] = clone(locationsSeed);
let pickupSpotsDb: PickupSpotDto[] = clone(pickupSpotsSeed);
let adminActionsDb: AdminActionDto[] = clone(adminActionsSeed);

let nextUserId = maxId(usersSeed) + 1;
let nextImageId = 9500;
let nextProductId = maxId(productsSeed) + 1;
let nextRentId = maxId(rentsSeed) + 1;
let nextReviewId = maxId(reviewsSeed) + 1;
let nextReportId = maxId(reportsSeed) + 1;
let nextLocationId = maxId(locationsSeed) + 1;
let nextPickupSpotId = maxId(pickupSpotsSeed) + 1;
let authTokenSeq = 0;

/** Restores every resource + id counter to the seed snapshot from `fixtures.ts`. */
export function resetMockData(): void {
  usersDb = clone(usersSeed);
  productsDb = clone(productsSeed);
  rentsDb = clone(rentsSeed);
  reviewsDb = clone(reviewsSeed);
  reportsDb = clone(reportsSeed);
  reportConversationsDb = clone(reportConversationsSeed);
  locationsDb = clone(locationsSeed);
  pickupSpotsDb = clone(pickupSpotsSeed);
  adminActionsDb = clone(adminActionsSeed);

  nextUserId = maxId(usersSeed) + 1;
  nextImageId = 9500;
  nextProductId = maxId(productsSeed) + 1;
  nextRentId = maxId(rentsSeed) + 1;
  nextReviewId = maxId(reviewsSeed) + 1;
  nextReportId = maxId(reportsSeed) + 1;
  nextLocationId = maxId(locationsSeed) + 1;
  nextPickupSpotId = maxId(pickupSpotsSeed) + 1;
  authTokenSeq = 0;
}

// The "logged-in" actor a base handler assumes when it needs to resolve
// `owner=self` / `role=renter|provider` without decoding a real JWT. Tests
// exercising a different actor should override the specific handler.
const DEFAULT_RENTER_ID = 1;
const DEFAULT_PROVIDER_ID = 2;
const DEFAULT_ADMIN_ID = 3;

// ---------------------------------------------------------------------------
// Shared helpers
// ---------------------------------------------------------------------------

async function readJsonBody<T>(request: Request): Promise<Partial<T>> {
  try {
    return (await request.json()) as Partial<T>;
  } catch {
    return {};
  }
}

const DEFAULT_PAGE_SIZE = 10;

function parsePage(url: URL): number {
  const raw = url.searchParams.get('page');
  const parsed = raw ? Number.parseInt(raw, 10) : 1;
  return Number.isFinite(parsed) && parsed >= 1 ? parsed : 1;
}

function paginate<T>(
  items: T[],
  requestUrl: string,
  pageSize: number = DEFAULT_PAGE_SIZE,
): { content: T[]; headers: { Link: string; 'X-Total-Count': string } } {
  const url = new URL(requestUrl);
  const page = parsePage(url);
  const totalCount = items.length;
  const totalPages = Math.max(1, Math.ceil(totalCount / pageSize));
  const currentPage = Math.min(page, totalPages);
  const start = (currentPage - 1) * pageSize;
  const content = items.slice(start, start + pageSize);
  return {
    content,
    headers: paginationHeaders(requestUrl, currentPage, totalPages, totalCount),
  };
}

function notFound(message: string): HttpResponse<{ errorMessage: string }[]> {
  return HttpResponse.json([{ errorMessage: message }], { status: 404 });
}

function toListUserDto(user: UserDto): Record<string, unknown> {
  return {
    id: user.id,
    name: user.name,
    surname: user.surname,
    email: user.email,
    role: user.role,
    enabled: user.enabled,
    verified: user.verified,
    cbu: user.cbu,
    profilePictureImageId: user.profilePictureImageId,
    deactivationReason: user.deactivationReason,
    deactivationSource: user.deactivationSource,
    deactivatedAt: user.deactivatedAt,
    invitedAsAdmin: user.invitedAsAdmin,
    isSelf: user.id === DEFAULT_ADMIN_ID,
    _links: user._links,
  };
}

// ---------------------------------------------------------------------------
// auth
// ---------------------------------------------------------------------------

/**
 * Unsigned JWT-shaped mock tokens (header.payload.signature) so the SPA's local
 * decoders (`auth/jwt.ts`: uid / roles) work both in node tests and in the
 * dev-browser worker (`browser.ts`). The signature is fake — the SPA never
 * verifies it (UX-only decode; the real backend is the authority).
 */
function toBase64Url(json: object): string {
  const b64 = btoa(JSON.stringify(json));
  return b64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');
}

function nextTokenPair(uid: number, roles: string[]): { accessToken: string; refreshToken: string } {
  authTokenSeq += 1;
  const header = toBase64Url({ alg: 'none', typ: 'JWT' });
  const make = (kind: string) =>
    `${header}.${toBase64Url({ uid, roles, kind, seq: authTokenSeq })}.mock-signature`;
  return { accessToken: make('access'), refreshToken: make('refresh') };
}

/** Resolves the mock identity from the Basic credentials: admin emails get ADMIN. */
function identityFromAuthHeader(authHeader: string): { uid: number; roles: string[] } {
  if (authHeader.startsWith('Basic ')) {
    try {
      const email = atob(authHeader.slice(6)).split(':')[0].toLowerCase();
      if (email.includes('admin')) {
        return { uid: 3, roles: ['ADMIN', 'USER'] };
      }
      if (email.includes('provider')) {
        return { uid: 2, roles: ['USER'] };
      }
    } catch {
      /* fall through to default */
    }
  }
  return { uid: DEFAULT_RENTER_ID, roles: ['USER'] };
}

export const authHandlers = [
  // POST /auth — login (Basic email:password), token redemption (Basic
  // email:token) or refresh (Bearer <refreshToken>, N0-5). The base handler
  // always succeeds; override with server.use(...) for 400/401/410 cases.
  http.post('*/api/auth', ({ request }) => {
    const authHeader = request.headers.get('authorization');
    if (!authHeader) {
      return HttpResponse.json([{ errorMessage: 'Falta el header Authorization.' }], { status: 400 });
    }
    if (!authHeader.startsWith('Basic ') && !authHeader.startsWith('Bearer ')) {
      return HttpResponse.json([{ errorMessage: 'Header Authorization mal formado.' }], { status: 400 });
    }
    const identity = identityFromAuthHeader(authHeader);
    const { accessToken, refreshToken } = nextTokenPair(identity.uid, identity.roles);
    return HttpResponse.json(
      { _links: { self: { href: `/api/users/${identity.uid}` } } },
      {
        status: 200,
        headers: {
          'X-Access-Token': accessToken,
          'X-Refresh-Token': refreshToken,
        },
      },
    );
  }),
  http.delete('*/api/auth', () => new HttpResponse(null, { status: 204 })),
];

// ---------------------------------------------------------------------------
// users
// ---------------------------------------------------------------------------

export const userHandlers = [
  http.get('*/api/users', ({ request }) => {
    const url = new URL(request.url);
    const search = url.searchParams.get('search');
    let items = usersDb;
    if (search) {
      const needle = search.toLowerCase();
      items = items.filter((user) => `${user.name} ${user.surname} ${user.email}`.toLowerCase().includes(needle));
    }
    const { content, headers } = paginate(items, request.url);
    return HttpResponse.json(content.map(toListUserDto), { status: 200, headers });
  }),
  http.post('*/api/users', async ({ request }) => {
    const contentType = request.headers.get('content-type') ?? '';
    // MIME real del contrato (`00 §7.7`): 'application/vnd.paw.user.token-request.v1+json'
    // (con PUNTO entre 'user' y 'token-request'). Se tolera además la forma legacy con
    // guion ('user-token-request', usada hoy por `api/queries/adminUsers.ts`) y el nombre
    // viejo 'user-reset' por si algún caller lo sigue mandando.
    if (
      contentType.includes('user.token-request') ||
      contentType.includes('user-token-request') ||
      contentType.includes('user-reset')
    ) {
      // Ramas 3/4 — siempre 202, nunca distingue si la cuenta existe (anti-enumeración).
      return new HttpResponse(null, { status: 202 });
    }

    const body = await readJsonBody<{ email: string; role?: 'ADMIN' }>(request);
    if (body.role === 'ADMIN') {
      const existing = usersDb.find((user) => user.email === body.email);
      if (existing) {
        return HttpResponse.json(
          [{ errorMessage: 'El email ya está registrado.', errorCode: 'USER_EXISTS' }],
          { status: 409, headers: { 'X-Rent-Slopes-Resource-Id': String(existing.id) } },
        );
      }
    }

    const id = nextUserId;
    nextUserId += 1;
    const created: UserDto = {
      id,
      name: '',
      surname: '',
      email: body.email ?? `nuevo.usuario.${id}@example.com`,
      role: body.role === 'ADMIN' ? 'ADMIN' : 'USER',
      enabled: true,
      verified: false,
      cbu: null,
      profilePictureImageId: null,
      deactivationReason: null,
      deactivationSource: null,
      deactivatedAt: null,
      invitedAsAdmin: body.role === 'ADMIN',
      missingPublishPrerequisites: [],
      hasActiveRents: false,
      bankTransferObligation: false,
      missingProfileFields: [],
      _links: { self: { href: `/api/users/${id}` } },
    };
    usersDb.push(created);
    return new HttpResponse(null, { status: 201, headers: { Location: `/api/users/${id}` } });
  }),
  http.get('*/api/users/:id', ({ params }) => {
    const id = Number(params.id);
    const found = usersDb.find((user) => user.id === id);
    if (!found) {
      return notFound('Usuario no encontrado.');
    }
    return HttpResponse.json(found, { status: 200 });
  }),
  http.patch('*/api/users/:id', async ({ params, request }) => {
    const id = Number(params.id);
    const idx = usersDb.findIndex((user) => user.id === id);
    if (idx === -1) {
      return notFound('Usuario no encontrado.');
    }
    const body = await readJsonBody<UserDto>(request);
    usersDb[idx] = { ...usersDb[idx], ...body };
    return HttpResponse.json(usersDb[idx], { status: 200 });
  }),
];

// ---------------------------------------------------------------------------
// images
// ---------------------------------------------------------------------------


export const imageHandlers = [
  // Base handler always 200s with a placeholder body — the fixtures don't
  // model a full image registry, only the numeric ids referenced elsewhere
  // (profilePictureImageId, imageIds, paymentImageId, photoIds). Override
  // per test for 403 (restricted image) / 404 scenarios.
  http.get('*/api/images/:id', ({ params }) => {
    // SVG real por id (determinístico) para que la demo en browser muestre
    // imágenes de verdad; los tests de node no inspeccionan el binario.
    const id = Number(params.id) || 0;
    const hues = [205, 155, 25, 275, 340, 95];
    const hue = hues[id % hues.length];
    const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480">` +
      `<rect width="640" height="480" fill="hsl(${hue},45%,82%)"/>` +
      `<path d="M0 360 L160 200 L280 320 L420 160 L640 380 L640 480 L0 480 Z" fill="hsl(${hue},40%,60%)"/>` +
      `<circle cx="520" cy="110" r="46" fill="hsl(${hue},70%,92%)"/>` +
      `<text x="24" y="452" font-family="sans-serif" font-size="28" fill="hsl(${hue},35%,35%)">RTS mock #${id}</text></svg>`;
    return new HttpResponse(svg, { status: 200, headers: { 'Content-Type': 'image/svg+xml' } });
  }),
  http.post('*/api/images', () => {
    const id = nextImageId;
    nextImageId += 1;
    return new HttpResponse(null, {
      status: 201,
      headers: {
        Location: `/api/images/${id}`,
        'X-Rent-Slopes-Resource-Id': String(id),
      },
    });
  }),
];

// ---------------------------------------------------------------------------
// products
// ---------------------------------------------------------------------------

export const productHandlers = [
  http.get('*/api/products', ({ request }) => {
    const url = new URL(request.url);
    let items = productsDb;

    const ownerParam = url.searchParams.get('owner');
    if (ownerParam) {
      const ownerId = ownerParam === 'self' ? DEFAULT_PROVIDER_ID : Number(ownerParam);
      items = items.filter((product) => product.providerId === ownerId);
    } else {
      const statusParam = url.searchParams.get('status');
      items = items.filter((product) => (statusParam ? product.status === statusParam : product.status === 'ACTIVE'));
    }

    const categoryParam = url.searchParams.get('category');
    if (categoryParam) {
      items = items.filter((product) => product.category === categoryParam);
    }
    const locationParam = url.searchParams.get('location');
    if (locationParam) {
      items = items.filter((product) => product.location === locationParam);
    }
    // ADMIN-only moderation filters (`GET /admin/products`, `01 §5 Ola 1` / S-F3.1) reused on
    // this same URN — titleQuery/providerQuery mirror `AdminProductCriteria`'s case-insensitive
    // `LIKE` on title / provider email.
    const titleQueryParam = url.searchParams.get('titleQuery');
    if (titleQueryParam) {
      const needle = titleQueryParam.toLowerCase();
      items = items.filter((product) => product.title.toLowerCase().includes(needle));
    }
    const providerQueryParam = url.searchParams.get('providerQuery');
    if (providerQueryParam) {
      const needle = providerQueryParam.toLowerCase();
      items = items.filter((product) => {
        const owner = usersDb.find((user) => user.id === product.providerId);
        return owner != null && owner.email.toLowerCase().includes(needle);
      });
    }

    const { content, headers } = paginate(items, request.url);
    return HttpResponse.json(content, { status: 200, headers });
  }),
  http.post('*/api/products', () => {
    const id = nextProductId;
    nextProductId += 1;
    return new HttpResponse(null, { status: 201, headers: { Location: `/api/products/${id}` } });
  }),
  http.get('*/api/products/:id', ({ params }) => {
    const id = Number(params.id);
    const found = productsDb.find((product) => product.id === id);
    if (!found) {
      return notFound('Producto no encontrado.');
    }
    return HttpResponse.json(found, { status: 200 });
  }),
  http.patch('*/api/products/:id', async ({ params, request }) => {
    const id = Number(params.id);
    const idx = productsDb.findIndex((product) => product.id === id);
    if (idx === -1) {
      return notFound('Producto no encontrado.');
    }
    const body = await readJsonBody<ProductDto>(request);
    productsDb[idx] = { ...productsDb[idx], ...body };
    return HttpResponse.json(productsDb[idx], { status: 200 });
  }),
  http.delete('*/api/products/:id', ({ params }) => {
    const id = Number(params.id);
    const idx = productsDb.findIndex((product) => product.id === id);
    if (idx === -1) {
      return notFound('Producto no encontrado.');
    }
    productsDb[idx] = { ...productsDb[idx], status: 'DELETED' };
    return new HttpResponse(null, { status: 204 });
  }),
];

// ---------------------------------------------------------------------------
// pickup-spots
// ---------------------------------------------------------------------------

export const pickupSpotHandlers = [
  http.get('*/api/users/:id/pickup-spots', ({ params, request }) => {
    const userId = Number(params.id);
    const items = pickupSpotsDb.filter((spot) => spot.userId === userId);
    const { content, headers } = paginate(items, request.url);
    return HttpResponse.json(content, { status: 200, headers });
  }),
  http.post('*/api/users/:id/pickup-spots', ({ params }) => {
    const userId = Number(params.id);
    const id = nextPickupSpotId;
    nextPickupSpotId += 1;
    return new HttpResponse(null, { status: 201, headers: { Location: `/api/users/${userId}/pickup-spots/${id}` } });
  }),
  http.get('*/api/users/:id/pickup-spots/:spotId', ({ params }) => {
    const spotId = Number(params.spotId);
    const found = pickupSpotsDb.find((spot) => spot.id === spotId);
    if (!found) {
      return notFound('Pickup spot no encontrado.');
    }
    return HttpResponse.json(found, { status: 200 });
  }),
  http.patch('*/api/users/:id/pickup-spots/:spotId', async ({ params, request }) => {
    const spotId = Number(params.spotId);
    const idx = pickupSpotsDb.findIndex((spot) => spot.id === spotId);
    if (idx === -1) {
      return notFound('Pickup spot no encontrado.');
    }
    const body = await readJsonBody<PickupSpotDto>(request);
    pickupSpotsDb[idx] = { ...pickupSpotsDb[idx], ...body };
    return HttpResponse.json(pickupSpotsDb[idx], { status: 200 });
  }),
  http.delete('*/api/users/:id/pickup-spots/:spotId', ({ params }) => {
    const spotId = Number(params.spotId);
    const idx = pickupSpotsDb.findIndex((spot) => spot.id === spotId);
    if (idx === -1) {
      return notFound('Pickup spot no encontrado.');
    }
    pickupSpotsDb.splice(idx, 1);
    return new HttpResponse(null, { status: 204 });
  }),
];

// ---------------------------------------------------------------------------
// rents
// ---------------------------------------------------------------------------

export const rentHandlers = [
  http.get('*/api/rents', ({ request }) => {
    const url = new URL(request.url);
    const role = url.searchParams.get('role');
    let items = rentsDb;
    if (role === 'renter') {
      items = items.filter((rent) => rent.renterId === DEFAULT_RENTER_ID);
    } else if (role === 'provider') {
      items = items.filter((rent) => rent.providerId === DEFAULT_PROVIDER_ID);
    }
    const { content, headers } = paginate(items, request.url);
    return HttpResponse.json(content, { status: 200, headers });
  }),
  http.post('*/api/rents', () => {
    const id = nextRentId;
    nextRentId += 1;
    return new HttpResponse(null, {
      status: 201,
      headers: {
        Location: `/api/rents/${id}`,
        'X-Rent-Slopes-Resource-Id': String(id),
      },
    });
  }),
  http.get('*/api/rents/:id', ({ params }) => {
    const id = Number(params.id);
    const found = rentsDb.find((rent) => rent.id === id);
    if (!found) {
      return notFound('Reserva no encontrada.');
    }
    return HttpResponse.json(found, { status: 200 });
  }),
  http.patch('*/api/rents/:id', async ({ params, request }) => {
    const id = Number(params.id);
    const idx = rentsDb.findIndex((rent) => rent.id === id);
    if (idx === -1) {
      return notFound('Reserva no encontrada.');
    }
    const body = await readJsonBody<RentDto>(request);
    rentsDb[idx] = { ...rentsDb[idx], ...body };
    return HttpResponse.json(rentsDb[idx], { status: 200 });
  }),
];

// ---------------------------------------------------------------------------
// reviews
// ---------------------------------------------------------------------------

export const reviewHandlers = [
  http.post('*/api/rents/:id/reviews', () => {
    const id = nextReviewId;
    nextReviewId += 1;
    return new HttpResponse(null, {
      status: 201,
      headers: {
        Location: `/api/reviews/${id}`,
        'X-Rent-Slopes-Resource-Id': String(id),
      },
    });
  }),
  http.get('*/api/reviews', ({ request }) => {
    const url = new URL(request.url);
    const productIdParam = url.searchParams.get('productId');
    const items = productIdParam
      ? reviewsDb.filter((review) => review.productId === Number(productIdParam))
      : reviewsDb;
    const { content, headers } = paginate(items, request.url);
    return HttpResponse.json(content, { status: 200, headers });
  }),
  http.get('*/api/reviews/:id', ({ params }) => {
    const id = Number(params.id);
    const found = reviewsDb.find((review) => review.id === id);
    if (!found) {
      return notFound('Reseña no encontrada.');
    }
    return HttpResponse.json(found, { status: 200 });
  }),
  http.patch('*/api/reviews/:id', async ({ params, request }) => {
    const id = Number(params.id);
    const idx = reviewsDb.findIndex((review) => review.id === id);
    if (idx === -1) {
      return notFound('Reseña no encontrada.');
    }
    const body = await readJsonBody<{ reply: string }>(request);
    reviewsDb[idx] = {
      ...reviewsDb[idx],
      reply: body.reply ?? reviewsDb[idx].reply,
      replyCreatedAt: new Date().toISOString(),
    };
    return HttpResponse.json(reviewsDb[idx], { status: 200 });
  }),
];

// ---------------------------------------------------------------------------
// reports (+ conversation)
// ---------------------------------------------------------------------------

export const reportHandlers = [
  http.post('*/api/reports', () => {
    const id = nextReportId;
    nextReportId += 1;
    return new HttpResponse(null, {
      status: 201,
      headers: {
        Location: `/api/reports/${id}`,
        'X-Rent-Slopes-Resource-Id': String(id),
      },
    });
  }),
  http.get('*/api/reports', ({ request }) => {
    const url = new URL(request.url);
    let items = reportsDb;
    // `product`: exact numeric id (the "by-product" screen, `?product={id}`) when the raw value
    // parses as one, otherwise a case-insensitive substring match against the product's title
    // (the dashboard's `productQuery` filter, `04 V5 §3` name mapping) — same query param, two
    // screens, disambiguated by shape (never both at once).
    const productParam = url.searchParams.get('product');
    if (productParam) {
      const asId = Number(productParam);
      if (Number.isInteger(asId) && String(asId) === productParam) {
        items = items.filter((report) => report.productId === asId);
      } else {
        const needle = productParam.toLowerCase();
        items = items.filter((report) => {
          const product = productsDb.find((p) => p.id === report.productId);
          return product ? product.title.toLowerCase().includes(needle) : false;
        });
      }
    }
    const reporterParam = url.searchParams.get('reporter');
    if (reporterParam) {
      const needle = reporterParam.toLowerCase();
      items = items.filter((report) => {
        if (report.reporterId == null) {
          return false;
        }
        const reporter = usersDb.find((u) => u.id === report.reporterId);
        return reporter ? reporter.email.toLowerCase().includes(needle) : false;
      });
    }
    const statusParam = url.searchParams.get('status');
    if (statusParam) {
      items = items.filter((report) => report.status === statusParam);
    }
    const reasonParam = url.searchParams.get('reason');
    if (reasonParam) {
      items = items.filter((report) => report.reason === reasonParam);
    }
    const fromParam = url.searchParams.get('from');
    if (fromParam) {
      items = items.filter((report) => report.createdAt.slice(0, 10) >= fromParam);
    }
    const toParam = url.searchParams.get('to');
    if (toParam) {
      items = items.filter((report) => report.createdAt.slice(0, 10) <= toParam);
    }
    const { content, headers } = paginate(items, request.url);
    return HttpResponse.json(content, { status: 200, headers });
  }),
  http.get('*/api/reports/:id', ({ params }) => {
    const id = Number(params.id);
    const found = reportsDb.find((report) => report.id === id);
    if (!found) {
      return notFound('Reporte no encontrado.');
    }
    return HttpResponse.json(found, { status: 200 });
  }),
  http.patch('*/api/reports/:id', async ({ params, request }) => {
    const id = Number(params.id);
    const idx = reportsDb.findIndex((report) => report.id === id);
    if (idx === -1) {
      return notFound('Reporte no encontrado.');
    }
    const body = await readJsonBody<{ resolution: ReportResolution }>(request);
    reportsDb[idx] = {
      ...reportsDb[idx],
      status: 'RESOLVED',
      resolution: body.resolution ?? reportsDb[idx].resolution,
      resolvedAt: new Date().toISOString(),
      resolvedByUserId: DEFAULT_ADMIN_ID,
    };
    return HttpResponse.json(reportsDb[idx], { status: 200 });
  }),
  http.get('*/api/reports/:id/conversation', ({ params, request }) => {
    const id = Number(params.id);
    const items = reportConversationsDb[id] ?? [];
    const { content, headers } = paginate(items, request.url);
    return HttpResponse.json(content, { status: 200, headers });
  }),
  http.post('*/api/reports/:id/conversation', async ({ params, request }) => {
    const id = Number(params.id);
    const body = await readJsonBody<{ text: string }>(request);
    const existing = reportConversationsDb[id] ?? [];
    const author: ConversationMessageDto['author'] = existing.length === 0 ? 'ADMIN' : 'PROVIDER';
    const message: ConversationMessageDto = {
      author,
      text: body.text ?? '',
      createdAt: new Date().toISOString(),
      _links: { report: { href: `/api/reports/${id}` } },
    };
    reportConversationsDb[id] = [...existing, message];
    return new HttpResponse(null, { status: 201, headers: { Location: `/api/reports/${id}/conversation` } });
  }),
];

// ---------------------------------------------------------------------------
// locations
// ---------------------------------------------------------------------------

export const locationHandlers = [
  http.get('*/api/locations', ({ request }) => {
    const url = new URL(request.url);
    let items = locationsDb;
    const statusParam = url.searchParams.get('status');
    const featuredParam = url.searchParams.get('featured');
    if (statusParam) {
      items = items.filter((location) => location.status === statusParam);
    } else if (featuredParam === 'true') {
      items = items.filter((location) => location.featured);
    } else {
      items = items.filter((location) => location.status === 'ACTIVE');
    }
    const { content, headers } = paginate(items, request.url);
    return HttpResponse.json(content, { status: 200, headers });
  }),
  http.post('*/api/locations', () => {
    const id = nextLocationId;
    nextLocationId += 1;
    return new HttpResponse(null, {
      status: 201,
      headers: {
        Location: `/api/locations/${id}`,
        'X-Rent-Slopes-Resource-Id': String(id),
      },
    });
  }),
  http.patch('*/api/locations/:id', async ({ params, request }) => {
    const id = Number(params.id);
    const idx = locationsDb.findIndex((location) => location.id === id);
    if (idx === -1) {
      return notFound('Location no encontrada.');
    }
    const body = await readJsonBody<LocationDto>(request);
    locationsDb[idx] = { ...locationsDb[idx], ...body };
    return HttpResponse.json(locationsDb[idx], { status: 200 });
  }),
];

// ---------------------------------------------------------------------------
// admin-actions (read-only audit log)
// ---------------------------------------------------------------------------

export const adminActionHandlers = [
  http.get('*/api/admin-actions', ({ request }) => {
    const url = new URL(request.url);
    let items = adminActionsDb;
    const actionType = url.searchParams.get('actionType');
    if (actionType) {
      items = items.filter((action) => action.actionType === actionType);
    }
    const actor = url.searchParams.get('actor');
    if (actor) {
      items = items.filter((action) => action.adminUserId === Number(actor));
    }
    const { content, headers } = paginate(items, request.url);
    return HttpResponse.json(content, { status: 200, headers });
  }),
];

// ---------------------------------------------------------------------------
// Combined default export
// ---------------------------------------------------------------------------

export const handlers = [
  ...authHandlers,
  ...userHandlers,
  ...imageHandlers,
  ...productHandlers,
  ...pickupSpotHandlers,
  ...rentHandlers,
  ...reviewHandlers,
  ...reportHandlers,
  ...locationHandlers,
  ...adminActionHandlers,
];
