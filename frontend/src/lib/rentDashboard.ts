/**
 * Dashboard row grouping — mirrors `RentServiceImpl.groupForActiveTab` / `groupForFinishedTab`
 * (`services/src/main/java/.../RentServiceImpl.java`) EXACTLY. In the JSP-era app this grouping
 * happened server-side (`RentDashboardView.groupedRows`, a `LinkedHashMap<String, List<RentData>>`
 * iterated by `dashboard/rents-list.jsp`); the REST `RentDto` has no such presentation concept
 * (`04-frontend-transfer-spec.md §"Datos / Endpoints"` for the renter/provider dashboard rows), so
 * the SPA re-derives the same row order/bucketing client-side from `rentStatus`/`finished` on each
 * `RentDto`. This is the ONLY place that logic lives — both dashboard screens (renter + provider)
 * import from here instead of re-implementing it.
 *
 * Row order (Activas tab) — mirrors `RentServiceImpl.ACTIVE_ROW_ORDER`, i.e. `RentStatus
 * .valuesForDashboardCategory(RentDashboardCategory.ACTIVE)`, which filters the Java enum's
 * declaration order (PENDING, APPROVED, REJECTED, CANCELLED, PAYMENT_PENDING, ...) down to the
 * ACTIVE-category values: PENDING, APPROVED, PAYMENT_PENDING, RETURN_PENDING. `RENT_STATUSES` in
 * `./domain` already preserves that same declaration order (`Object.values` on an object literal
 * written in Java-enum order), so filtering it the same way reproduces the row order exactly
 * without hardcoding a second list that could drift.
 *
 * Row bucketing (Finalizadas tab) — mirrors `RentServiceImpl.groupForFinishedTab`: every rent in
 * this tab is `PAYMENT_ACCEPTED` or `RETURNED` (the FINISHED dashboard category holds exactly
 * those two statuses — see `RentStatus.java`'s enum declaration); the two rows split on
 * `RentData.isFinished()` — surfaced on the DTO as the `finished` boolean — not a
 * client-recomputed date comparison. Never re-derive `finished` from `rentTo` here: the backend is
 * the single source of truth for "today" (`RentData.of(rent, ..., today)`), and the DTO already
 * carries the resolved bit.
 */
import {
  RENT_STATUS_SLUG,
  RentDashboardCategory,
  rentStatusesForDashboardCategory,
} from './domain';
import type { RentStatus } from './domain';

/** Minimal shape every dashboard grouping function needs — any `RentDto` satisfies this. */
export interface DashboardRent {
  rentStatus: RentStatus;
  finished: boolean;
}

/** One collapsible row of the dashboard (`DashboardRowGroup`): a stable slug + its bucketed rents, in row order. */
export interface DashboardRowGroupData<T extends DashboardRent> {
  slug: string;
  items: T[];
}

/** `RentStatus.valuesForDashboardCategory(RentDashboardCategory.ACTIVE)`, i.e. PENDING/APPROVED/PAYMENT_PENDING/RETURN_PENDING in that order. */
export const ACTIVE_ROW_ORDER: readonly RentStatus[] = rentStatusesForDashboardCategory(
  RentDashboardCategory.ACTIVE,
);

/** The two fixed rows of the Finalizadas tab (`FinishedDashboardRow` Java enum), in declaration order. */
export const FINISHED_ROW_SLUGS = {
  CONFIRMED: 'confirmed',
  COMPLETED: 'completed',
} as const;

/**
 * Buckets `rents` (any mix of ACTIVE-category statuses) into the 4 fixed ACTIVE rows, in
 * `ACTIVE_ROW_ORDER`. A row with no matches is still present with an empty `items` array — the
 * JSP renders it as an explicit "sin reservas" row rather than hiding it, and callers rely on that
 * (`docs/testing.md`-equivalent expectation for this SPA: exact structural parity).
 */
export function groupActiveRents<T extends DashboardRent>(
  rents: readonly T[],
): DashboardRowGroupData<T>[] {
  const buckets = new Map<RentStatus, T[]>();
  for (const status of ACTIVE_ROW_ORDER) {
    buckets.set(status, []);
  }
  for (const rent of rents) {
    buckets.get(rent.rentStatus)?.push(rent);
  }
  return ACTIVE_ROW_ORDER.map((status) => ({
    slug: RENT_STATUS_SLUG[status],
    items: buckets.get(status) ?? [],
  }));
}

/**
 * Splits `rents` (all `PAYMENT_ACCEPTED`, i.e. the FINISHED dashboard category) into the
 * `confirmed` (not yet finished) / `completed` (finished) rows, per-rent `finished` flag — mirrors
 * `RentData.isFinished()` / `groupForFinishedTab` exactly, including row order (confirmed first).
 */
export function groupFinishedRents<T extends DashboardRent>(
  rents: readonly T[],
): DashboardRowGroupData<T>[] {
  const confirmed: T[] = [];
  const completed: T[] = [];
  for (const rent of rents) {
    (rent.finished ? completed : confirmed).push(rent);
  }
  return [
    { slug: FINISHED_ROW_SLUGS.CONFIRMED, items: confirmed },
    { slug: FINISHED_ROW_SLUGS.COMPLETED, items: completed },
  ];
}
