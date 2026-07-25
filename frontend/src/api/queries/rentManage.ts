// `/rents/{id}` (gestión) — S-F2.3 (`04 V4 §3`, `05 §S-F2.3`).
//
// `isViewerProvider` NO viaja en el DTO (evita el R5 de `00 §1`: un recurso genérico no debe
// decirte "quién sos vos mirando esto"). La pantalla lo deriva comparando `getCurrentUserId()`
// contra `renterId`/`providerId` — mismo patrón que `isCurrentUserAdmin`/`isOwner` en
// `productDetail.ts`.
//
// `canReview` SÍ viaja embebido (`05 §S-F2.4` "Si falla": es un hecho de negocio ya calculado
// server-side, igual que `stale`/`missingPublishPrerequisites` en otros DTOs — nunca se
// recalcula con una regla de fecha/estado en el cliente).
//
// `progressNodes`/`progressConnectors` NO viajan (open_question #2 de `04 V4`, resuelta acá por
// "derivarlos client-side, son presentación pura") — `RentProgressStepper`/`lib/rentActions.ts`
// derivan el estado visual 100% de `status`.
//
// `product` es un link (`_links.product`), nunca embebido (R15) — la pantalla resuelve
// título/imágenes con `useProductDetail(productId)` (ya existe, `api/queries/productDetail.ts`).
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import type { QueryClient } from '@tanstack/react-query';
import { client } from '../client';
import type { RentStatus } from '../../lib/domain';

export type RentManagePaymentMethod = 'CASH' | 'UPLOAD';
export type RentManagePaymentPreference = 'CASH' | 'BANK_TRANSFER' | 'BOTH';

export interface RentManagePickupSpot {
  description: string;
  availabilityFrom?: string | null;
  availabilityTo?: string | null;
}

export interface RentManageDto {
  id: number;
  status: RentStatus;
  renterId: number;
  providerId: number;
  productId: number;
  renterFullName: string;
  renterEmail: string;
  providerFullName: string;
  providerEmail: string;
  providerAddress?: string | null;
  providerCbu?: string | null;
  dateFrom: string;
  dateTo: string;
  totalDays: number;
  pricePerDay: number;
  totalPrice: number;
  currency: string;
  paymentPreference: RentManagePaymentPreference;
  paymentMethod?: RentManagePaymentMethod;
  paymentImageId?: number | null;
  /** Lets the front pick the proof viewer without depending on an <img> onError fallback. */
  paymentProofPdf?: boolean;
  selectedPickupSpot?: RentManagePickupSpot | null;
  /** Renter PAYMENT_ACCEPTED: whether the rental period already ended (return button enabled). */
  canInitiateReturn: boolean;
  /** Renter terminal + no review yet + review window still open — server-computed, never re-derived client-side. */
  canReview: boolean;
  _links: {
    self: { href: string };
    product: { href: string };
    /** Present only once a review exists for this rent (R14, conditional link). */
    review?: { href: string };
  };
}

export interface RentManagePatchBody {
  status?: RentStatus;
  paymentMethod?: RentManagePaymentMethod;
  paymentImageId?: number;
}

export function rentManageQueryKey(rentId: number | null): readonly unknown[] {
  return ['rents', rentId, 'manage'];
}

/** `GET /rents/{id}` — 403 if the caller is neither the renter nor the provider of this rent. */
export function useRentManage(rentId: number | null) {
  return useQuery({
    queryKey: rentManageQueryKey(rentId),
    queryFn: async (): Promise<RentManageDto> => {
      const res = await client.get<RentManageDto>(`/rents/${rentId}`);
      return res.data;
    },
    enabled: rentId != null,
    // A 403/404 debe propagarse tal cual a `errorPageProps` — no reintentar un estado terminal.
    retry: false,
  });
}

function patchRentManageCache(qc: QueryClient, rentId: number | null, patch: Partial<RentManageDto>): void {
  qc.setQueryData<RentManageDto>(rentManageQueryKey(rentId), (old) => (old ? { ...old, ...patch } : old));
}

/**
 * `PATCH /rents/{id}` — the single verb behind every transition (respond/cancel/pay/return),
 * body built by `lib/rentActions.ts#rentActionPatchBody`. `200` + entity -> `setQueryData`
 * (contract in `App.tsx`); a `409` (invalid transition, race with the expiry cron, double-click)
 * propagates to the caller untouched — no optimistic update, ever, per `05 §S-F2.3` done-test.
 */
export function usePatchRentManage(rentId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (body: RentManagePatchBody) => {
      const res = await client.patch<RentManageDto>(`/rents/${rentId}`, body);
      return res.data;
    },
    onSuccess: (data) => patchRentManageCache(qc, rentId, data),
  });
}

export interface RentReviewDto {
  id: number;
  rentId: number;
  productId: number;
  reviewerId: number;
  rating: number;
  comment: string;
  createdAt: string;
  reply?: string;
  replyCreatedAt?: string;
  photoIds: number[];
}

/** Strips the `/api` prefix baked into every `_links` href — `client`'s own `baseURL` is already `/api` (same helper as `api/queries/favorites.ts#toClientPath`, forwarding the href as-is would double it up). */
function toClientPath(href: string): string {
  return href.startsWith('/api') ? href.slice('/api'.length) : href;
}

/**
 * Resolves the review embedded via `_links.review` (R14: only fetched when the link is
 * present — never `GET /reviews?rentId=` which isn't a documented query, and never a 404
 * probe for rents without a review yet).
 */
export function useRentReviewByHref(href: string | undefined) {
  return useQuery({
    queryKey: ['reviews', 'byHref', href],
    queryFn: async (): Promise<RentReviewDto> => {
      const res = await client.get<RentReviewDto>(toClientPath(href as string));
      return res.data;
    },
    enabled: !!href,
  });
}

/**
 * `PATCH /reviews/{id} {reply}` (`04 V4 §3` "Formularios" — `reviewReplyForm`): the reply is an
 * attribute of the review itself, not a sub-resource/action on the rent. Only rendered by the
 * caller when `isProvider && review && !review.reply` (a provider replies once). Keyed by the
 * same `href` as `useRentReviewByHref` so a successful reply updates the exact cache entry the
 * page already reads from — no `invalidateQueries`/refetch needed for a 200 + full entity.
 */
export function useReplyToReview(href: string | undefined) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (reply: string): Promise<RentReviewDto> => {
      const res = await client.patch<RentReviewDto>(toClientPath(href as string), { reply });
      return res.data;
    },
    onSuccess: (data) => {
      qc.setQueryData(['reviews', 'byHref', href], data);
    },
  });
}
