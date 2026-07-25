// `GET /products/{id}/availability` — S-F1.4 (`04 V1 §4`, `05 §S-F1.4`).
//
// Same URN serves two payloads by role (`01 §5`, pattern `00 §9` reports):
// public callers get blocked dates + special prices (what `detail.jsp` today
// consumes as `blockedDatesJson`/`specialPricesJson`); the product OWNER
// additionally gets `rents` — the active rents **denormalized** (renter name +
// total price + currency + status, `04 §2 D-03`) so the front never loops
// `GET /rents/{id}` per row (N+1 prohibited, `docs/guidelines.md`).
//
// This screen (`/products/:id/availability`) is owner-only by UX intent, but
// the endpoint itself does not 403 a non-owner — it just omits `rents`. The
// page treats the ABSENCE of `rents` in the response as "not the owner" and
// renders the shared 403 `<ErrorPage/>` (`04 §4`: "ProtectedRoute client-side:
// requiere sesión + verificación de ownership contra el producto cargado").
import { useQuery } from '@tanstack/react-query';
import { client } from '../client';
import type { Currency, RentStatus } from '../../lib/domain';

export interface AvailabilityRangeDto {
  /** ISO date (YYYY-MM-DD), inclusive. */
  from: string;
  /** ISO date (YYYY-MM-DD), inclusive. */
  to: string;
}

export interface AvailabilitySpecialPriceDto {
  from: string;
  to: string;
  amount: number;
}

/** Denormalized active rent — owner payload only (`04 §2 D-03`, avoids N+1). */
export interface AvailabilityRentDto {
  id: number;
  from: string;
  to: string;
  renterName: string;
  totalPrice: number;
  currency: Currency;
  status: RentStatus;
}

export interface ProductAvailabilityDto {
  paused: boolean;
  defaultPrice: number;
  currency: Currency;
  specialPrices: AvailabilitySpecialPriceDto[];
  pausedRanges: AvailabilityRangeDto[];
  /** Present only for the product owner. Its absence means "not the owner". */
  rents?: AvailabilityRentDto[];
}

export function productAvailabilityQueryKey(productId: number | null): readonly unknown[] {
  return ['productAvailability', productId];
}

export function useProductAvailability(productId: number | null) {
  return useQuery({
    queryKey: productAvailabilityQueryKey(productId),
    queryFn: async () => {
      const res = await client.get<ProductAvailabilityDto>(`/products/${productId}/availability`);
      return res.data;
    },
    enabled: productId != null,
  });
}
