// `/dashboard/received` (role=provider) — S-F2.2 (`04 V4 §2`, `05 §S-F2.2`).
//
// `GET /rents?role=provider&filter=&page=` (Link + `X-Total-Count`, `01 §5 Ola 2`). `role` is
// always forced to `"provider"` here — never accepted as a caller-supplied param (same
// rationale as `owner=self` in `api/queries/myListings.ts`).
//
// The row shape mirrors the backend `RentData` DTO 1:1 (`service-contracts/.../dto/RentData
// .java`, `04 V4 §1` "Datos / Endpoints"): denormalized — `productTitle`/`productImageIds`/
// `location`/`otherUser`/`finished` travel embedded on every row, so the dashboard never N+1s a
// `GET /products/{id}` or `GET /users/{id}` per row (`docs/guidelines.md`). This is a
// provider-scoped, self-contained module — it does NOT import the sibling renter-dashboard
// module (`api/queries/rentsDashboard.ts`, S-F2.1): each dashboard screen owns its own query-key
// namespace so neither depends on a file it doesn't own (fan-out worker isolation), even though
// both hit the same `/rents` resource with the same wire shape.
//
// Tab badge counts (`RentTabs`): there is no dedicated "count per category" endpoint (`04 V4 §1`
// open question, `05 §S-F2.1` "si falla" — same decision applies here). Fetch the 4 filter
// combinations at `page=1` and read `X-Total-Count` from each (`useReceivedDashboardTabCounts`).
// Its query keys equal `useReceivedDashboardPage`'s key for `page=1`, so when the current tab IS
// page 1 (always true for "activas", which never paginates) the two hooks share the same
// TanStack Query cache entry instead of double-fetching the same request. `totalCount` on the
// combined result is the GRAND total across every tab (mirrors `RentDashboardView.totalCount`,
// NOT the selected tab's count) — it drives both "no reservations at all" (CTA to `/publish`)
// and the `counter` noun pluralization, never the selected tab's own count.
import { keepPreviousData, useQueries, useQuery } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';
import type { Currency, RentStatus } from '../../lib/domain';

/** `RentFilterTab` slugs (`webapp/.../dto/RentFilterTab.java`), in declaration order. */
export const RECEIVED_DASHBOARD_FILTER_SLUGS = ['activas', 'finalizadas', 'caducadas', 'rechazadas'] as const;

export type ReceivedDashboardFilter = (typeof RECEIVED_DASHBOARD_FILTER_SLUGS)[number];

const DEFAULT_FILTER: ReceivedDashboardFilter = 'activas';

/** Mirrors `RentFilterTab.fromSlugOrDefault` — an unknown/missing slug falls back to `activas`. */
export function receivedDashboardFilterFromSlugOrDefault(
  slug: string | null | undefined,
): ReceivedDashboardFilter {
  if (slug && (RECEIVED_DASHBOARD_FILTER_SLUGS as readonly string[]).includes(slug)) {
    return slug as ReceivedDashboardFilter;
  }
  return DEFAULT_FILTER;
}

/** One row of `GET /rents?role=provider&filter=&page=` — mirrors `RentData` (`service-contracts/.../dto/RentData.java`). */
export interface ReceivedRentDto {
  rentId: number;
  rentStatus: RentStatus;
  productId: number;
  productTitle: string;
  productImageIds: number[];
  /** Raw `Location` code (mirrors `CatalogProductDto.location`) — resolve via `GET /locations` for display. */
  location: string;
  /** The renter's display name (the counterparty, since this view is always `role=provider`). */
  otherUser: string;
  rentFrom: string;
  rentTo: string;
  priceAtRentTime: number;
  currency: Currency;
  finished: boolean;
  // `canReview` is deliberately NOT modeled here: it is a renter-only fact (`04 V4 §2` "ningún
  // RentCard de esta vista muestra el CTA de reseña, nunca pasar reviewableRentIds") — even if a
  // future backend response embedded it, this module must never read or forward it.
}

export interface ReceivedDashboardPageResult {
  content: ReceivedRentDto[];
  links: Record<string, string>;
  totalCount: number;
}

export const receivedDashboardKeys = {
  list: (filter: ReceivedDashboardFilter, page: number) => ['receivedDashboard', filter, page] as const,
};

async function fetchReceivedDashboardPage(
  filter: ReceivedDashboardFilter,
  page: number,
): Promise<ReceivedDashboardPageResult> {
  const res = await client.get<ReceivedRentDto[]>('/rents', { params: { role: 'provider', filter, page } });
  const totalCountHeader = res.headers['x-total-count'];
  return {
    content: res.data,
    links: parseLinkHeader(res.headers.link),
    totalCount: totalCountHeader != null ? Number(totalCountHeader) : res.data.length,
  };
}

/** Current tab's page of rents. */
export function useReceivedDashboardPage(filter: ReceivedDashboardFilter, page: number) {
  return useQuery({
    queryKey: receivedDashboardKeys.list(filter, page),
    queryFn: () => fetchReceivedDashboardPage(filter, page),
    placeholderData: keepPreviousData,
  });
}

export interface ReceivedDashboardTabCounts {
  /** `X-Total-Count` per filter slug, for the `RentTabs` badges. */
  counts: Record<ReceivedDashboardFilter, number>;
  /** Grand total across every tab — see module doc. */
  totalCount: number;
  isLoading: boolean;
  /** True when any of the 4 per-tab requests failed — the page-level DS-02 guard aggregates this. */
  isError: boolean;
  error: unknown;
}

/**
 * Tab badge counts + grand total. See module doc for why this is 4 requests instead of a
 * dedicated endpoint.
 */
export function useReceivedDashboardTabCounts(): ReceivedDashboardTabCounts {
  return useQueries({
    queries: RECEIVED_DASHBOARD_FILTER_SLUGS.map((filter) => ({
      queryKey: receivedDashboardKeys.list(filter, 1),
      queryFn: () => fetchReceivedDashboardPage(filter, 1),
      placeholderData: keepPreviousData,
    })),
    combine: (results) => {
      const counts = Object.fromEntries(
        RECEIVED_DASHBOARD_FILTER_SLUGS.map((filter, i) => [filter, results[i].data?.totalCount ?? 0]),
      ) as Record<ReceivedDashboardFilter, number>;
      return {
        counts,
        totalCount: RECEIVED_DASHBOARD_FILTER_SLUGS.reduce((sum, filter) => sum + counts[filter], 0),
        isLoading: results.some((r) => r.isLoading),
        isError: results.some((r) => r.isError),
        error: results.find((r) => r.error != null)?.error,
      };
    },
  });
}
