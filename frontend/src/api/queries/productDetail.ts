// `/products/{id}` + sub-resources — S-F1.3 (`04 V1 §3`, `05 §S-F1.3`).
//
// Rating: `GET /products/{id}` es MIME "decorated" (`Accept: application/vnd.paw.product
// .decorated.v1+json`, `00 §5 R22`) — el promedio/conteo viajan en headers custom
// `X-Rent-Slopes-Average-Rating` / `X-Rent-Slopes-Rating-Count` en vez de como atributo
// crudo del body. El hook combina body + headers en un único objeto `averageRating`/
// `ratingCount`; si el mock/backend todavía no manda los headers (ver `test/msw/handlers.ts`,
// que hoy solo devuelve `rating`/`ratingCount` en el body), cae de vuelta a esos campos del
// body — nunca los recalcula client-side.
//
// Precio: nunca se calcula en el cliente (`docs/domain-and-layering.md`). `useProductQuote`
// pega a `GET /products/{id}/quote?from=&to=` cada vez que cambia el rango — la key de
// TanStack Query incluye `from`/`to`, así que un cambio de rango observa una key nueva y una
// respuesta tardía de una key vieja nunca pisa el resultado mostrado (protege la race
// documentada en `04 §2`, que hoy solo el modal JSP evita con un contador de secuencia).
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { QueryClient } from '@tanstack/react-query';
import { client } from '../client';
import { getAccess } from '../../auth/tokenStore';

export type ProductStatusName =
  | 'ACTIVE'
  | 'PAUSED'
  | 'DELETED'
  | 'PENDING_LOCATION'
  | 'UNDER_REVIEW'
  | 'PAUSED_NO_PICKUP_SPOT';

export interface PickupSpotDto {
  id: number;
  userId: number;
  description: string;
  availabilityFrom: string | null;
  availabilityTo: string | null;
  _links: { self: { href: string } };
}

export interface PriceDto {
  id: number;
  priceFrom: string;
  priceTo: string | null;
  amount: number;
  currency: string;
}

export interface SpecialPriceDto {
  from: string;
  to: string;
  amount: number;
}

export interface ProductDetailDto {
  id: number;
  title: string;
  description: string;
  location: string;
  condition: string;
  size: string | null;
  brand: string;
  gender: string;
  category: string;
  paymentPreference: string;
  status: string;
  createdAt: string;
  providerId: number;
  defaultPrice: PriceDto;
  effectivePrice: PriceDto;
  /** Raw body fallback — the decorated headers are the authoritative source when present. */
  rating?: number;
  ratingCount?: number;
  imageIds: number[];
  pickupSpots: PickupSpotDto[];
  /** Embedded on the decorated DTO (`04 §2`) — resolved/deduped special-price segments for the calendar; also consumed by `EditProductPage`. */
  specialPrices?: SpecialPriceDto[];
  _links: {
    self: { href: string };
    provider: { href: string };
    images: { href: string };
    quote: { href: string };
    availability: { href: string };
  };
}

/** Merged shape the page consumes: body + decorated rating headers, always present as numbers. */
export interface ProductDetail extends ProductDetailDto {
  averageRating: number;
  ratingCount: number;
}

export interface QuoteSegment {
  from: string;
  to: string;
  pricePerDay: number;
  days: number;
  subtotal: number;
}

export interface QuoteResponse {
  total: number;
  segments: QuoteSegment[];
}

export interface CreateRentBody {
  productId: number;
  startDate: string;
  endDate: string;
  pickupSpotId: number;
}

export interface CreateReportBody {
  productId: number;
  reason: string;
  comments?: string;
}

const PRODUCT_DECORATED_ACCEPT = 'application/vnd.paw.product.decorated.v1+json';
const AVERAGE_RATING_HEADER = 'x-rent-slopes-average-rating';
const RATING_COUNT_HEADER = 'x-rent-slopes-rating-count';

export function productDetailQueryKey(productId: number | null): readonly unknown[] {
  return ['products', productId, 'detail'];
}

/** `GET /products/{id}` — público; ver arriba para el manejo de rating decorated. */
export function useProductDetail(productId: number | null) {
  return useQuery({
    queryKey: productDetailQueryKey(productId),
    queryFn: async (): Promise<ProductDetail> => {
      const res = await client.get<ProductDetailDto>(`/products/${productId}`, {
        headers: { Accept: PRODUCT_DECORATED_ACCEPT },
      });
      const headerRating = res.headers[AVERAGE_RATING_HEADER];
      const headerCount = res.headers[RATING_COUNT_HEADER];
      return {
        ...res.data,
        averageRating: headerRating != null ? Number(headerRating) : (res.data.rating ?? 0),
        ratingCount: headerCount != null ? Number(headerCount) : (res.data.ratingCount ?? 0),
      };
    },
    enabled: productId != null,
    // A 404/403 debe propagarse tal cual a `errorPageProps` — no reintentar un estado terminal.
    retry: false,
  });
}

/** `GET /products/{id}/quote?from=&to=` — público. Solo corre con un rango completo (ambas fechas). */
export function useProductQuote(productId: number | null, from?: string, to?: string) {
  return useQuery({
    queryKey: ['products', productId, 'quote', from, to],
    queryFn: async ({ signal }): Promise<QuoteResponse> => {
      const res = await client.get<QuoteResponse>(`/products/${productId}/quote`, {
        params: { from, to },
        signal,
      });
      return res.data;
    },
    enabled: productId != null && !!from && !!to,
  });
}

/** `POST /rents {productId, startDate, endDate, pickupSpotId}` (Ola 2) → 201, sin body relevante acá. */
export function useCreateRent() {
  return useMutation({
    mutationFn: async (body: CreateRentBody) => {
      await client.post('/rents', body);
    },
  });
}

/** `POST /reports {productId, reason, comments}` (Ola 3) → 201. */
export function useReportProduct() {
  return useMutation({
    mutationFn: async (body: CreateReportBody) => {
      await client.post('/reports', body);
    },
  });
}

function patchProductDetailCache(
  qc: QueryClient,
  productId: number | null,
  patch: Partial<ProductDetailDto>,
): void {
  qc.setQueryData<ProductDetail>(productDetailQueryKey(productId), (old) =>
    old ? { ...old, ...patch } : old,
  );
}

/** `PATCH /products/{id} {status}` — admin pausar/reanudar (`01 §5 Ola 1`). */
export function useUpdateProductStatus(productId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (status: ProductStatusName) => {
      const res = await client.patch<ProductDetailDto>(`/products/${productId}`, { status });
      return res.data;
    },
    onSuccess: (data) => patchProductDetailCache(qc, productId, data),
  });
}

/** `DELETE /products/{id}` — admin eliminar (`01 §5 Ola 1`) → 204, sin body. */
export function useDeleteProduct(productId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      await client.delete(`/products/${productId}`);
    },
    onSuccess: () => patchProductDetailCache(qc, productId, { status: 'DELETED' }),
  });
}

function base64UrlToBase64(segment: string): string {
  const base64 = segment.replace(/-/g, '+').replace(/_/g, '/');
  const paddingLength = (4 - (base64.length % 4)) % 4;
  return base64 + '='.repeat(paddingLength);
}

/**
 * Local (unverified) decode of the `roles` claim — same rationale as
 * `auth/ProtectedRoute.tsx`'s role gate and `api/queries/users.ts#getCurrentUserId`: pure UX
 * (show/hide the admin actions menu), the server re-validates `@PreAuthorize("hasRole('ADMIN')")`
 * on every mutating request regardless of what this returns.
 */
export function isCurrentUserAdmin(): boolean {
  const token = getAccess();
  if (!token) {
    return false;
  }
  const payloadSegment = token.split('.')[1];
  if (!payloadSegment) {
    return false;
  }
  try {
    const decoded = atob(base64UrlToBase64(payloadSegment));
    const payload = JSON.parse(decoded) as { roles?: string | string[]; role?: string | string[] };
    const claim = payload.roles ?? payload.role;
    const roles = claim == null ? [] : Array.isArray(claim) ? claim : [claim];
    return roles.includes('ADMIN') || roles.includes('ROLE_ADMIN');
  } catch {
    return false;
  }
}
