// `/rents` (renter/provider dashboard list) — S-F2.1 (`04 V4 §1`, `05 §S-F2.1`).
//
// `GET /rents?role=&filter=&page=` (Link + `X-Total-Count`, `01 §5 Ola 2`). The row shape
// mirrors the backend `RentData` DTO 1:1 (`04 §1 "Datos / Endpoints"`): denormalized —
// `productTitle`/`productImageIds`/`location`/`otherUser` travel embedded so the dashboard
// never N+1s a `GET /products/{id}` per row (`docs/guidelines.md`). `canReview` is a
// server-computed fact embedded on the DTO (renter-only; `04` note), never re-derived
// client-side.
//
// Tab badge counts (`RentTabs`): there is no dedicated "count per category" endpoint
// (`04 §1` open question). Decision (`05 §S-F2.1` "Si falla"): fetch the 4 filter
// combinations at `page=1` and read `X-Total-Count` from each — `useRentDashboardTabCounts`.
// Its query keys are identical to `useRentsDashboardPage`'s key for `page=1`, so when the
// screen's selected page IS 1 the two hooks share the same TanStack Query cache entry
// instead of double-fetching the same request.
import { keepPreviousData, useQueries, useQuery } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';
import type { Currency, RentStatus } from '../../lib/domain';

export type RentDashboardRole = 'renter' | 'provider';

/** `RentFilterTab` slugs (`webapp/.../dto/RentFilterTab.java`), in declaration order. */
export const RENT_DASHBOARD_FILTER_SLUGS = ['activas', 'finalizadas', 'caducadas', 'rechazadas'] as const;

export type RentDashboardFilter = (typeof RENT_DASHBOARD_FILTER_SLUGS)[number];

const DEFAULT_FILTER: RentDashboardFilter = 'activas';

/** Mirrors `RentFilterTab.fromSlugOrDefault` — an unknown/missing slug falls back to `activas`. */
export function rentDashboardFilterFromSlugOrDefault(slug: string | null | undefined): RentDashboardFilter {
  if (slug && (RENT_DASHBOARD_FILTER_SLUGS as readonly string[]).includes(slug)) {
    return slug as RentDashboardFilter;
  }
  return DEFAULT_FILTER;
}

/** One row of `GET /rents?role=&filter=&page=` — mirrors `RentData` (`service-contracts/.../dto/RentData.java`). */
export interface RentDto {
  rentId: number;
  rentStatus: RentStatus;
  productId: number;
  productTitle: string;
  productImageIds: number[];
  /** Raw `Location` code (mirrors `CatalogProductDto.location`) — resolve via `GET /locations` for display. */
  location: string;
  /** Counterparty display name: the provider's for `role=renter`, the renter's for `role=provider`. */
  otherUser: string;
  rentFrom: string;
  rentTo: string;
  priceAtRentTime: number;
  currency: Currency;
  finished: boolean;
  /** Renter-only review eligibility, server-computed. Absent/false for `role=provider`. */
  canReview?: boolean;
}

export interface RentsDashboardPageResult {
  content: RentDto[];
  links: Record<string, string>;
  totalCount: number;
}

export const rentsDashboardKeys = {
  list: (role: RentDashboardRole, filter: RentDashboardFilter, page: number) =>
    ['rentsDashboard', role, filter, page] as const,
};

async function fetchRentsDashboardPage(
  role: RentDashboardRole,
  filter: RentDashboardFilter,
  page: number,
): Promise<RentsDashboardPageResult> {
  const res = await client.get<RentDto[]>('/rents', { params: { role, filter, page } });
  const totalCountHeader = res.headers['x-total-count'];
  return {
    content: res.data,
    links: parseLinkHeader(res.headers.link),
    totalCount: totalCountHeader != null ? Number(totalCountHeader) : res.data.length,
  };
}

/** Current tab's page of rents. */
export function useRentsDashboardPage(role: RentDashboardRole, filter: RentDashboardFilter, page: number) {
  return useQuery({
    queryKey: rentsDashboardKeys.list(role, filter, page),
    queryFn: () => fetchRentsDashboardPage(role, filter, page),
    placeholderData: keepPreviousData,
  });
}

export interface RentDashboardTabCounts {
  /** `X-Total-Count` per filter slug, for the `RentTabs` badges. */
  counts: Record<RentDashboardFilter, number>;
  /** Grand total across every tab — decides "no rents at all" and feeds the `counter.filtered` noun pluralization (mirrors `RentDashboardView.totalCount`, NOT the selected tab's count). */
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
export function useRentDashboardTabCounts(role: RentDashboardRole): RentDashboardTabCounts {
  return useQueries({
    queries: RENT_DASHBOARD_FILTER_SLUGS.map((filter) => ({
      queryKey: rentsDashboardKeys.list(role, filter, 1),
      queryFn: () => fetchRentsDashboardPage(role, filter, 1),
      placeholderData: keepPreviousData,
    })),
    combine: (results) => {
      const counts = Object.fromEntries(
        RENT_DASHBOARD_FILTER_SLUGS.map((filter, i) => [filter, results[i].data?.totalCount ?? 0]),
      ) as Record<RentDashboardFilter, number>;
      return {
        counts,
        totalCount: RENT_DASHBOARD_FILTER_SLUGS.reduce((sum, filter) => sum + counts[filter], 0),
        isLoading: results.some((r) => r.isLoading),
        isError: results.some((r) => r.isError),
        error: results.find((r) => r.error != null)?.error,
      };
    },
  });
}
