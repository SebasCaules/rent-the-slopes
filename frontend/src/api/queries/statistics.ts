// `GET /products/{id}/statistics` — S-F1.9 (`04 V3 §5`, `05 §S-F1.9`).
//
// Owner-only on the backend (`@productAccessHandler.isOwner`, mirrors the legacy
// `ProductStatisticsController.productStats` `@PreAuthorize`) — a non-owner
// request 403s. This module does not attempt a client-side ownership pre-check
// (role/ownership guards are UX-only, `04 §1.6`); the page maps the error via
// `errorPageProps`/`<ErrorPage/>` (`api/client.ts`).
//
// DTO shape: not specified in exhaustive detail by `01 §5` (open question flagged
// in `04 V3 §5`) — assumed to mirror `models/ProductStatistics.java` 1:1
// field-for-field. Every chart value (doughnut dash geometry, bar heights, the
// heatmap month set) is precomputed server-side by that class's constructor — this
// module and the page only format/translate, they never recompute chart geometry.
import { useQuery } from '@tanstack/react-query';
import { client } from '../client';
import type { Currency } from '../../lib/domain';

export interface DoughnutSliceDto {
  /** e.g. "doughnut-slice--active" (`stats.css`) — status suffix drives the legend swatch + hover pairing. */
  cssClass: string;
  /** RAW i18n message code (e.g. "productStats.doughnut.active"), NOT translated text — resolve with `t(label)` (D-14). */
  label: string;
  count: number;
  percent: number;
  dashLength: number;
  dashGap: number;
  dashOffset: number;
}

export interface MonthRefDto {
  year: number;
  /** 1-12 (`java.time.Month#getValue()`). */
  monthValue: number;
}

export interface MonthlyValueDto {
  month: MonthRefDto;
  value: number;
  barHeightPercent: number;
}

export interface ProductStatisticsDto {
  productId: number;
  productTitle: string;
  currency: Currency;
  /** Rents that reached the FINISHED dashboard category — shown as "Completed rents". */
  approvedRents: number;
  totalRents: number;
  totalRevenue: number;
  totalViews: number;
  identifiedViewers: number;
  /** Fraction (0..1), null when `identifiedViewers === 0`. */
  conversionRate: number | null;
  /** Days, null when there are no completed rents. */
  averageRentDurationDays: number | null;
  reviewCount: number;
  /** null when there are no reviews. */
  averageRating: number | null;
  repeatRenters: number;
  rentStatusSlices: DoughnutSliceDto[];
  /** Exactly 12 entries, oldest to newest. */
  viewsLast12Months: MonthlyValueDto[];
  /** Exactly 12 entries, oldest to newest. */
  revenueLast12Months: MonthlyValueDto[];
  /** `monthValue` (1-12) of the THIS-YEAR calendar months that had a completed rent — membership set, not an index. */
  monthsWithRentsThisYear: number[];
}

export function productStatisticsQueryKey(productId: number | null): readonly unknown[] {
  return ['products', productId, 'statistics'];
}

export function useProductStatistics(productId: number | null) {
  return useQuery({
    queryKey: productStatisticsQueryKey(productId),
    queryFn: async () => {
      const res = await client.get<ProductStatisticsDto>(`/products/${productId}/statistics`);
      return res.data;
    },
    enabled: productId != null,
  });
}

/** `fmt:formatNumber ... maxFractionDigits="2" minFractionDigits="2"` (grouping on) — revenue big-number card. */
export function formatGrouped2(value: number): string {
  return value.toLocaleString(undefined, { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

/** `fmt:formatNumber ... groupingUsed="false"` — monthly revenue bar tooltip (no thousands separator). */
export function formatFixed2(value: number): string {
  return value.toFixed(2);
}

/** `fmt:formatNumber type="percent" maxFractionDigits="2" minFractionDigits="2"` — `conversionRate` is a 0..1 fraction. */
export function formatPercent(fraction: number): string {
  return `${(fraction * 100).toFixed(2)}%`;
}
