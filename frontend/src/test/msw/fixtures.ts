/**
 * Typed MSW fixtures for Rent The Slopes, derived from
 * `0_Plans/rest-migration/swagger-ui/openapi.yaml` (30 paths, 35 schemas).
 *
 * These are the SEED datasets — `handlers.ts` clones them into its own
 * mutable in-memory "database" per module load and exposes `resetMockData()`
 * to restore this exact snapshot between tests. Import from here directly
 * when a test only needs to read/assert against the canonical fixtures
 * (e.g. `import { products } from '../test/msw/fixtures'`).
 */

// ---------------------------------------------------------------------------
// Shared primitives
// ---------------------------------------------------------------------------

export interface LinkRef {
  href: string;
}

export type Currency = 'ARS' | 'USD' | 'EUR';
export type PaymentPreference = 'CASH' | 'BANK_TRANSFER' | 'BOTH';

// ---------------------------------------------------------------------------
// UserDto
// ---------------------------------------------------------------------------

export type UserRole = 'USER' | 'ADMIN';
export type DeactivationSource = 'SELF' | 'ADMIN';
export type MissingProfileField = 'ADDRESS' | 'AVAILABILITY_FROM' | 'AVAILABILITY_TO';

export interface UserDto {
  id: number;
  name: string;
  surname: string;
  email: string;
  role: UserRole;
  enabled: boolean;
  verified: boolean;
  cbu: string | null;
  profilePictureImageId: number | null;
  deactivationReason: string | null;
  deactivationSource: DeactivationSource | null;
  deactivatedAt: string | null;
  invitedAsAdmin: boolean;
  /** Only present on `GET /users` (list, ADMIN) — omitted on `GET/PATCH /users/{id}` (self). */
  isSelf?: boolean;
  /** Self-only — omitted for the list variant. */
  missingPublishPrerequisites?: string[];
  /** Self-only — omitted for the list variant. */
  hasActiveRents?: boolean;
  /** Self-only — omitted for the list variant. */
  bankTransferObligation?: boolean;
  /** Self-only — omitted for the list variant. */
  missingProfileFields?: MissingProfileField[];
  _links: {
    self: LinkRef;
    profilePicture?: LinkRef;
    /** Self-only. */
    favorites?: LinkRef;
    /** Self-only. */
    pickupSpots?: LinkRef;
    /** Self-only. */
    history?: LinkRef;
    /** Self-only — `/products?owner={id}`. */
    products?: LinkRef;
  };
}

export const users: UserDto[] = [
  {
    id: 1,
    name: 'Julieta',
    surname: 'Fernández',
    email: 'renter@example.com',
    role: 'USER',
    enabled: true,
    verified: true,
    cbu: null,
    profilePictureImageId: null,
    deactivationReason: null,
    deactivationSource: null,
    deactivatedAt: null,
    invitedAsAdmin: false,
    missingPublishPrerequisites: ['PICKUP_SPOTS'],
    hasActiveRents: true,
    bankTransferObligation: false,
    missingProfileFields: [],
    _links: {
      self: { href: '/api/users/1' },
      favorites: { href: '/api/users/1/favorites' },
      pickupSpots: { href: '/api/users/1/pickup-spots' },
      history: { href: '/api/users/1/history' },
    },
  },
  {
    id: 2,
    name: 'Martín',
    surname: 'Olmedo',
    email: 'provider@example.com',
    role: 'USER',
    enabled: true,
    verified: true,
    cbu: '0000003100000000000001',
    profilePictureImageId: 9001,
    deactivationReason: null,
    deactivationSource: null,
    deactivatedAt: null,
    invitedAsAdmin: false,
    missingPublishPrerequisites: [],
    hasActiveRents: true,
    bankTransferObligation: true,
    missingProfileFields: [],
    _links: {
      self: { href: '/api/users/2' },
      profilePicture: { href: '/api/images/9001' },
      favorites: { href: '/api/users/2/favorites' },
      pickupSpots: { href: '/api/users/2/pickup-spots' },
      history: { href: '/api/users/2/history' },
      products: { href: '/api/products?owner=2' },
    },
  },
  {
    id: 3,
    name: 'Carla',
    surname: 'Bianchi',
    email: 'admin@example.com',
    role: 'ADMIN',
    enabled: true,
    verified: true,
    cbu: null,
    profilePictureImageId: null,
    deactivationReason: null,
    deactivationSource: null,
    deactivatedAt: null,
    invitedAsAdmin: false,
    missingPublishPrerequisites: [],
    hasActiveRents: false,
    bankTransferObligation: false,
    missingProfileFields: [],
    _links: {
      self: { href: '/api/users/3' },
      favorites: { href: '/api/users/3/favorites' },
      pickupSpots: { href: '/api/users/3/pickup-spots' },
      history: { href: '/api/users/3/history' },
    },
  },
];

// ---------------------------------------------------------------------------
// PickupSpotDto
// ---------------------------------------------------------------------------

export interface PickupSpotDto {
  id: number;
  userId: number;
  description: string;
  availabilityFrom: string | null;
  availabilityTo: string | null;
  _links: {
    self: LinkRef;
  };
}

export const pickupSpots: PickupSpotDto[] = [
  {
    id: 1,
    userId: 2,
    description: 'Local en el centro de Bariloche',
    availabilityFrom: '09:00:00',
    availabilityTo: '18:00:00',
    _links: { self: { href: '/api/users/2/pickup-spots/1' } },
  },
  {
    id: 2,
    userId: 2,
    description: 'Depósito en Km 5, San Carlos de Bariloche',
    availabilityFrom: null,
    availabilityTo: null,
    _links: { self: { href: '/api/users/2/pickup-spots/2' } },
  },
];

// ---------------------------------------------------------------------------
// PriceDto + ProductDto
// ---------------------------------------------------------------------------

export interface PriceDto {
  id: number;
  priceFrom: string;
  priceTo: string | null;
  amount: number;
  currency: Currency;
}

export interface ProductDto {
  id: number;
  title: string;
  description: string;
  location: string;
  condition: string;
  size: string | null;
  brand: string;
  gender: string;
  category: string;
  paymentPreference: PaymentPreference;
  status: string;
  createdAt: string;
  providerId: number;
  defaultPrice: PriceDto;
  effectivePrice: PriceDto;
  rating: number;
  ratingCount: number;
  imageIds: number[];
  pickupSpots: PickupSpotDto[];
  /** Only present when the query is `GET /products?owner=self`. */
  stale?: boolean;
  _links: {
    self: LinkRef;
    provider: LinkRef;
    images: LinkRef;
    quote: LinkRef;
    availability: LinkRef;
  };
}

export const products: ProductDto[] = [
  {
    id: 101,
    title: 'Campera de esquí premium',
    description: 'Campera impermeable y térmica, ideal para pistas exigentes.',
    location: 'BARILOCHE',
    condition: 'LIKE_NEW',
    size: 'M',
    brand: 'Rossignol',
    gender: 'UNISEX',
    category: 'CLOTHING',
    paymentPreference: 'BOTH',
    status: 'ACTIVE',
    createdAt: '2026-05-10T14:30:00',
    providerId: 2,
    defaultPrice: { id: 9101, priceFrom: '2020-01-01', priceTo: null, amount: 25, currency: 'USD' },
    effectivePrice: { id: 9101, priceFrom: '2020-01-01', priceTo: null, amount: 25, currency: 'USD' },
    rating: 4.5,
    ratingCount: 12,
    imageIds: [9101, 9102],
    pickupSpots: [pickupSpots[0]],
    _links: {
      self: { href: '/api/products/101' },
      provider: { href: '/api/users/2' },
      images: { href: '/api/products/101/images' },
      quote: { href: '/api/products/101/quote' },
      availability: { href: '/api/products/101/availability' },
    },
  },
  {
    id: 102,
    title: 'Botas de esquí talle 42',
    description: 'Botas rígidas de competición, calce preciso.',
    location: 'BARILOCHE',
    condition: 'GOOD',
    size: '42',
    brand: 'Salomon',
    gender: 'MALE',
    category: 'FOOTWEAR',
    paymentPreference: 'CASH',
    status: 'ACTIVE',
    createdAt: '2026-05-12T09:00:00',
    providerId: 2,
    defaultPrice: { id: 9102, priceFrom: '2020-01-01', priceTo: null, amount: 15000, currency: 'ARS' },
    effectivePrice: { id: 9102, priceFrom: '2020-01-01', priceTo: null, amount: 15000, currency: 'ARS' },
    rating: 4,
    ratingCount: 3,
    imageIds: [9103],
    pickupSpots: [pickupSpots[0], pickupSpots[1]],
    _links: {
      self: { href: '/api/products/102' },
      provider: { href: '/api/users/2' },
      images: { href: '/api/products/102/images' },
      quote: { href: '/api/products/102/quote' },
      availability: { href: '/api/products/102/availability' },
    },
  },
  {
    id: 103,
    title: 'Set de esquís all-mountain',
    description: 'Esquís 170cm con fijaciones incluidas.',
    location: 'USHUAIA',
    condition: 'GOOD',
    size: null,
    brand: 'Atomic',
    gender: 'UNISEX',
    category: 'EQUIPMENT',
    paymentPreference: 'BOTH',
    status: 'ACTIVE',
    createdAt: '2026-04-20T11:15:00',
    providerId: 2,
    defaultPrice: { id: 9103, priceFrom: '2020-01-01', priceTo: null, amount: 40, currency: 'USD' },
    effectivePrice: { id: 9103, priceFrom: '2020-01-01', priceTo: null, amount: 40, currency: 'USD' },
    rating: 5,
    ratingCount: 1,
    imageIds: [9104],
    pickupSpots: [pickupSpots[1]],
    _links: {
      self: { href: '/api/products/103' },
      provider: { href: '/api/users/2' },
      images: { href: '/api/products/103/images' },
      quote: { href: '/api/products/103/quote' },
      availability: { href: '/api/products/103/availability' },
    },
  },
  {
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
    status: 'PAUSED',
    createdAt: '2026-03-02T16:45:00',
    providerId: 2,
    defaultPrice: { id: 9104, priceFrom: '2020-01-01', priceTo: null, amount: 10, currency: 'EUR' },
    effectivePrice: { id: 9104, priceFrom: '2020-01-01', priceTo: null, amount: 10, currency: 'EUR' },
    rating: 0,
    ratingCount: 0,
    imageIds: [9105],
    pickupSpots: [pickupSpots[0]],
    _links: {
      self: { href: '/api/products/104' },
      provider: { href: '/api/users/2' },
      images: { href: '/api/products/104/images' },
      quote: { href: '/api/products/104/quote' },
      availability: { href: '/api/products/104/availability' },
    },
  },
  {
    id: 105,
    title: 'Pantalón de nieve talle L',
    description: 'Pantalón acolchado, tiro alto, tirantes desmontables.',
    location: 'BARILOCHE',
    condition: 'LIKE_NEW',
    size: 'L',
    brand: 'The North Face',
    gender: 'FEMALE',
    category: 'CLOTHING',
    paymentPreference: 'BOTH',
    status: 'ACTIVE',
    createdAt: '2026-05-18T08:00:00',
    providerId: 2,
    defaultPrice: { id: 9105, priceFrom: '2020-01-01', priceTo: null, amount: 30, currency: 'USD' },
    effectivePrice: { id: 9105, priceFrom: '2020-01-01', priceTo: null, amount: 30, currency: 'USD' },
    rating: 4.8,
    ratingCount: 6,
    imageIds: [9106, 9107],
    pickupSpots: [pickupSpots[0]],
    _links: {
      self: { href: '/api/products/105' },
      provider: { href: '/api/users/2' },
      images: { href: '/api/products/105/images' },
      quote: { href: '/api/products/105/quote' },
      availability: { href: '/api/products/105/availability' },
    },
  },
];

// ---------------------------------------------------------------------------
// RentDto
// ---------------------------------------------------------------------------

export type RentStatus =
  | 'PENDING'
  | 'APPROVED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'PAYMENT_PENDING'
  | 'PAYMENT_ACCEPTED'
  | 'PAYMENT_CANCELLED'
  | 'EXPIRED'
  | 'PAYMENT_ACCEPTANCE_EXPIRED'
  | 'RETURN_PENDING'
  | 'RETURNED'
  | 'RETURN_LATE';

export type PaymentMethod = 'UPLOAD' | 'CASH';

export interface RentDto {
  id: number;
  productId: number;
  renterId: number;
  providerId: number;
  from: string;
  to: string;
  status: RentStatus;
  totalPrice: number;
  currency: Currency;
  paymentPreference: PaymentPreference;
  paymentMethod?: PaymentMethod;
  paymentImageId?: number;
  pickupSpotId: number;
  _links: {
    self: LinkRef;
    product: LinkRef;
    /** Only visible for the provider (participant), never for third parties. */
    renter?: LinkRef;
    /** Only present once a payment proof has been attached. */
    paymentImage?: LinkRef;
    /** Only present once the rent has been reviewed. */
    review?: LinkRef;
  };
}

export const rents: RentDto[] = [
  {
    id: 1,
    productId: 101,
    renterId: 1,
    providerId: 2,
    from: '2026-08-01',
    to: '2026-08-05',
    status: 'PENDING',
    totalPrice: 100,
    currency: 'USD',
    paymentPreference: 'BOTH',
    pickupSpotId: 1,
    _links: {
      self: { href: '/api/rents/1' },
      product: { href: '/api/products/101' },
      renter: { href: '/api/users/1' },
    },
  },
  {
    id: 2,
    productId: 102,
    renterId: 1,
    providerId: 2,
    from: '2026-08-10',
    to: '2026-08-12',
    status: 'APPROVED',
    totalPrice: 30000,
    currency: 'ARS',
    paymentPreference: 'CASH',
    pickupSpotId: 1,
    _links: {
      self: { href: '/api/rents/2' },
      product: { href: '/api/products/102' },
      renter: { href: '/api/users/1' },
    },
  },
  {
    id: 3,
    productId: 103,
    renterId: 1,
    providerId: 2,
    from: '2026-07-15',
    to: '2026-07-20',
    status: 'PAYMENT_ACCEPTED',
    totalPrice: 200,
    currency: 'USD',
    paymentPreference: 'BOTH',
    paymentMethod: 'UPLOAD',
    paymentImageId: 9201,
    pickupSpotId: 2,
    _links: {
      self: { href: '/api/rents/3' },
      product: { href: '/api/products/103' },
      renter: { href: '/api/users/1' },
      paymentImage: { href: '/api/images/9201' },
    },
  },
  {
    id: 4,
    productId: 105,
    renterId: 1,
    providerId: 2,
    from: '2026-06-01',
    to: '2026-06-04',
    status: 'RETURNED',
    totalPrice: 90,
    currency: 'USD',
    paymentPreference: 'BOTH',
    paymentMethod: 'CASH',
    pickupSpotId: 1,
    _links: {
      self: { href: '/api/rents/4' },
      product: { href: '/api/products/105' },
      renter: { href: '/api/users/1' },
      review: { href: '/api/reviews/1' },
    },
  },
];

// ---------------------------------------------------------------------------
// ReviewDto
// ---------------------------------------------------------------------------

export interface ReviewDto {
  id: number;
  rentId: number;
  productId: number;
  reviewerId: number;
  rating: number;
  comment: string;
  createdAt: string;
  /** Omitted until the provider replies. */
  reply?: string;
  /** Omitted until the provider replies. */
  replyCreatedAt?: string;
  photoIds: number[];
  _links: {
    self: LinkRef;
    rent: LinkRef;
    product: LinkRef;
  };
}

export const reviews: ReviewDto[] = [
  {
    id: 1,
    rentId: 4,
    productId: 105,
    reviewerId: 1,
    rating: 5,
    comment: 'Excelente producto, tal cual la descripción. Volvería a alquilar.',
    createdAt: '2026-06-05T10:00:00',
    reply: '¡Gracias por elegirnos, Julieta!',
    replyCreatedAt: '2026-06-05T18:30:00',
    photoIds: [9301, 9302],
    _links: {
      self: { href: '/api/reviews/1' },
      rent: { href: '/api/rents/4' },
      product: { href: '/api/products/105' },
    },
  },
  {
    id: 2,
    rentId: 12,
    productId: 101,
    reviewerId: 1,
    rating: 4,
    comment: 'Buena campera, un poco grande para mi talle.',
    createdAt: '2026-05-02T09:20:00',
    photoIds: [],
    _links: {
      self: { href: '/api/reviews/2' },
      rent: { href: '/api/rents/12' },
      product: { href: '/api/products/101' },
    },
  },
  {
    id: 3,
    rentId: 13,
    productId: 102,
    reviewerId: 1,
    rating: 3,
    comment: 'Cumplió, pero llegó con un rayón menor.',
    createdAt: '2026-04-18T15:40:00',
    photoIds: [9303],
    _links: {
      self: { href: '/api/reviews/3' },
      rent: { href: '/api/rents/13' },
      product: { href: '/api/products/102' },
    },
  },
];

// ---------------------------------------------------------------------------
// ReportDto + ConversationMessageDto
// ---------------------------------------------------------------------------

export type ReportReason =
  | 'INAPPROPRIATE_CONTENT'
  | 'FRAUDULENT_LISTING'
  | 'MISLEADING_INFO'
  | 'PROHIBITED_ITEM'
  | 'SPAM_DUPLICATE'
  | 'OTHER';

export type ReportStatus = 'PENDING' | 'RESOLVED' | 'REJECTED';

export type ReportResolution =
  | 'NO_ACTION'
  | 'PRODUCT_PAUSED'
  | 'PRODUCT_DELETED'
  | 'USER_DEACTIVATED'
  | 'PROVIDER_DELETED_PRODUCT';

export interface ReportDto {
  id: number;
  productId: number;
  /** Omitted when the consumer is the provider of the reported product. */
  reporterId?: number;
  reason: ReportReason;
  comments: string | null;
  status: ReportStatus;
  resolution: ReportResolution | null;
  createdAt: string;
  resolvedAt: string | null;
  resolvedByUserId: number | null;
  hasAdminQuestion: boolean;
  hasProviderResponse: boolean;
  isAwaitingProviderResponse: boolean;
  /** ADMIN view only (D-21). */
  conflictOfInterest?: boolean;
  _links: {
    self: LinkRef;
    product: LinkRef;
    /** Omitted when the consumer is the provider (payload por rol). */
    reporter?: LinkRef;
    conversation: LinkRef;
  };
}

export const reports: ReportDto[] = [
  {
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
    _links: {
      self: { href: '/api/reports/1' },
      product: { href: '/api/products/104' },
      reporter: { href: '/api/users/1' },
      conversation: { href: '/api/reports/1/conversation' },
    },
  },
  {
    id: 2,
    productId: 101,
    reporterId: 1,
    reason: 'MISLEADING_INFO',
    comments: 'La descripción no menciona que tiene una mancha.',
    status: 'RESOLVED',
    resolution: 'PRODUCT_PAUSED',
    createdAt: '2026-06-20T08:30:00',
    resolvedAt: '2026-06-22T10:00:00',
    resolvedByUserId: 3,
    hasAdminQuestion: true,
    hasProviderResponse: true,
    isAwaitingProviderResponse: false,
    _links: {
      self: { href: '/api/reports/2' },
      product: { href: '/api/products/101' },
      reporter: { href: '/api/users/1' },
      conversation: { href: '/api/reports/2/conversation' },
    },
  },
  {
    id: 3,
    productId: 102,
    reporterId: 1,
    reason: 'SPAM_DUPLICATE',
    comments: null,
    status: 'REJECTED',
    resolution: 'NO_ACTION',
    createdAt: '2026-05-30T17:00:00',
    resolvedAt: '2026-05-31T09:00:00',
    resolvedByUserId: 3,
    hasAdminQuestion: false,
    hasProviderResponse: false,
    isAwaitingProviderResponse: false,
    _links: {
      self: { href: '/api/reports/3' },
      product: { href: '/api/products/102' },
      reporter: { href: '/api/users/1' },
      conversation: { href: '/api/reports/3/conversation' },
    },
  },
];

export interface ConversationMessageDto {
  author: 'ADMIN' | 'PROVIDER';
  text: string;
  createdAt: string;
  _links: {
    report: LinkRef;
  };
}

/** Keyed by `reportId`. Report 2 is the one with a full admin↔provider exchange. */
export const reportConversations: Record<number, ConversationMessageDto[]> = {
  2: [
    {
      author: 'ADMIN',
      text: '¿Podés confirmar si la mancha reportada afecta el funcionamiento de la prenda?',
      createdAt: '2026-06-21T09:00:00',
      _links: { report: { href: '/api/reports/2' } },
    },
    {
      author: 'PROVIDER',
      text: 'Es solo estética, ya la pausé y voy a subir fotos actualizadas.',
      createdAt: '2026-06-21T14:20:00',
      _links: { report: { href: '/api/reports/2' } },
    },
  ],
};

// ---------------------------------------------------------------------------
// LocationDto
// ---------------------------------------------------------------------------

export type LocationStatus = 'ACTIVE' | 'PENDING' | 'REJECTED';

export interface LocationDto {
  id: number;
  city: string;
  region: string;
  status: LocationStatus;
  /** Only set when `status=ACTIVE`. */
  slug: string | null;
  featured: boolean;
  /** ADMIN only — `null`/absent for `status=ACTIVE` created directly. */
  requesterId?: number | null;
  requestedAt: string;
  _links: {
    self: LinkRef;
    /** ADMIN only. */
    requester?: LinkRef;
  };
}

export const locations: LocationDto[] = [
  {
    id: 1,
    city: 'Bariloche',
    region: 'Río Negro',
    status: 'ACTIVE',
    slug: 'bariloche',
    featured: true,
    requesterId: null,
    requestedAt: '2025-01-10T00:00:00',
    _links: { self: { href: '/api/locations/1' } },
  },
  {
    id: 2,
    city: 'Ushuaia',
    region: 'Tierra del Fuego',
    status: 'ACTIVE',
    slug: 'ushuaia',
    featured: true,
    requesterId: null,
    requestedAt: '2025-01-10T00:00:00',
    _links: { self: { href: '/api/locations/2' } },
  },
  {
    id: 3,
    city: 'Las Leñas',
    region: 'Mendoza',
    status: 'PENDING',
    slug: null,
    featured: false,
    requesterId: 1,
    requestedAt: '2026-07-10T11:00:00',
    _links: {
      self: { href: '/api/locations/3' },
      requester: { href: '/api/users/1' },
    },
  },
  {
    id: 4,
    city: 'Chapelco',
    region: 'Neuquén',
    status: 'REJECTED',
    slug: null,
    featured: false,
    requesterId: 2,
    requestedAt: '2026-06-01T09:30:00',
    _links: {
      self: { href: '/api/locations/4' },
      requester: { href: '/api/users/2' },
    },
  },
];

// ---------------------------------------------------------------------------
// AdminActionDto
// ---------------------------------------------------------------------------

export type AdminActionType =
  | 'USER_DEACTIVATED'
  | 'USER_REACTIVATED'
  | 'USER_PROMOTED'
  | 'USER_DEMOTED'
  | 'PRODUCT_PAUSED'
  | 'PRODUCT_RESUMED'
  | 'PRODUCT_DELETED'
  | 'PRODUCT_REVIEW_STARTED'
  | 'PRODUCT_REVIEW_ENDED'
  | 'REPORT_RESOLVED'
  | 'REPORT_REJECTED'
  | 'BULK_REPORTS_RESOLVED';

export type AdminActionTargetType = 'USER' | 'PRODUCT' | 'REPORT';

export interface AdminActionDto {
  id: number;
  adminUserId: number;
  actionType: AdminActionType;
  targetType: AdminActionTargetType;
  targetId: number;
  reason: string | null;
  createdAt: string;
  _links: {
    self: LinkRef;
    admin: LinkRef;
    /** Points at `/users/{targetId}`, `/products/{targetId}` or `/reports/{targetId}` depending on `targetType`. */
    target: LinkRef;
  };
}

export const adminActions: AdminActionDto[] = [
  {
    id: 1,
    adminUserId: 3,
    actionType: 'PRODUCT_PAUSED',
    targetType: 'PRODUCT',
    targetId: 104,
    reason: 'Reporte pendiente de revisión (contenido de fotos).',
    createdAt: '2026-06-22T10:00:00',
    _links: {
      self: { href: '/api/admin-actions/1' },
      admin: { href: '/api/users/3' },
      target: { href: '/api/products/104' },
    },
  },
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
];

// ---------------------------------------------------------------------------
// Pagination header helper (RFC 8288 `Link` + `X-Total-Count`)
// ---------------------------------------------------------------------------

/**
 * Builds the `Link` (rels first/prev/next/last, RFC 8288) + `X-Total-Count`
 * response headers for a paginated list, preserving every other query param
 * already present on `url`. `prev` is omitted on page 1, `next` is omitted
 * on the last page — matching the contract in `00-decisiones-y-convenciones.md`.
 */
export function paginationHeaders(
  url: string,
  page: number,
  totalPages: number,
  totalCount: number,
): { Link: string; 'X-Total-Count': string } {
  const [base, query = ''] = url.split('?');
  const lastPage = Math.max(totalPages, 1);
  const currentPage = Math.min(Math.max(page, 1), lastPage);

  const urlForPage = (targetPage: number): string => {
    const params = new URLSearchParams(query);
    params.set('page', String(targetPage));
    return `${base}?${params.toString()}`;
  };

  const rels: string[] = [`<${urlForPage(1)}>; rel="first"`];
  if (currentPage > 1) {
    rels.push(`<${urlForPage(currentPage - 1)}>; rel="prev"`);
  }
  if (currentPage < lastPage) {
    rels.push(`<${urlForPage(currentPage + 1)}>; rel="next"`);
  }
  rels.push(`<${urlForPage(lastPage)}>; rel="last"`);

  return {
    Link: rels.join(', '),
    'X-Total-Count': String(totalCount),
  };
}
