/**
 * calendarShared — pure date / range / price utilities shared by DateRangePicker
 * and AvailabilityCalendar. Ported from `assets/js/calendar-shared.js`
 * (`window.CalendarShared`). Pure functions only: no DOM, no React.
 *
 * The DOM cell builders of the original (`appendDayNumber`, `appendPriceSpan`)
 * are not ported — the components render those spans as JSX. The JSON-attribute
 * parsers (`parseRanges`, `parsePricing`) become typed-prop converters
 * (`toDateRanges`, `compactCurrencySymbol`) since React props arrive structured.
 */

/** Inclusive date range as ISO-8601 (`YYYY-MM-DD`) strings, as the server sends it. */
export interface IsoRange {
  from: string;
  to: string;
}

/** Inclusive date range materialized to local-midnight `Date`s. */
export interface DateRange {
  from: Date;
  to: Date;
}

/**
 * A server-resolved special-price segment (inclusive ISO bounds).
 * Segments are already resolved and non-overlapping — see {@link priceForDate}.
 */
export interface PriceSegment {
  from: string;
  to: string;
  amount: number;
}

// ---- Date parsing / formatting ----

/** Parse an ISO-8601 date string (YYYY-MM-DD) → local-midnight Date or null. */
export function parseIso(raw?: string | null): Date | null {
  if (!raw) {
    return null;
  }
  const p = raw.split('-');
  if (p.length !== 3) {
    return null;
  }
  const d = new Date(Number(p[0]), Number(p[1]) - 1, Number(p[2]));
  return isNaN(d.getTime()) ? null : d;
}

/** Format a Date to YYYY-MM-DD. */
export function fmtIso(d: Date): string {
  return (
    d.getFullYear() +
    '-' +
    String(d.getMonth() + 1).padStart(2, '0') +
    '-' +
    String(d.getDate()).padStart(2, '0')
  );
}

/** Strip the time component from a Date, returning a new local-midnight Date. */
export function normalizeDate(d: Date): Date {
  return new Date(d.getFullYear(), d.getMonth(), d.getDate());
}

// ---- Date comparison ----

/** True when both dates are set and fall on the same local-midnight instant. */
export function sameDay(a?: Date | null, b?: Date | null): boolean {
  return !!(a && b && a.getTime() === b.getTime());
}

/** True when t is strictly between s and e (exclusive on both ends). */
export function isBetween(t?: Date | null, s?: Date | null, e?: Date | null): boolean {
  return !!(t && s && e && t.getTime() > s.getTime() && t.getTime() < e.getTime());
}

// ---- Range helpers ----

/** True if date falls inside any (inclusive) range in the array. */
export function isInRange(date: Date, ranges: readonly DateRange[]): boolean {
  const t = date.getTime();
  for (const range of ranges) {
    if (t >= range.from.getTime() && t <= range.to.getTime()) {
      return true;
    }
  }
  return false;
}

/**
 * Convert ISO ranges (props) into Date ranges, discarding any entry where either
 * bound is unparseable. Typed-prop equivalent of the original `parseRanges(json)`.
 */
export function toDateRanges(ranges?: readonly IsoRange[]): DateRange[] {
  return (ranges ?? [])
    .map((r) => ({ from: parseIso(r.from), to: parseIso(r.to) }))
    .filter((r): r is DateRange => !!(r.from && r.to));
}

/**
 * True if the inclusive range [start, end] overlaps any entry in blockedRanges.
 * Used to reject a user's date selection that would span a blocked period.
 */
export function rangeContainsBlocked(
  start: Date,
  end: Date,
  blockedRanges: readonly DateRange[],
): boolean {
  for (const r of blockedRanges) {
    if (r.from.getTime() <= end.getTime() && r.to.getTime() >= start.getTime()) {
      return true;
    }
  }
  return false;
}

// ---- Pricing ----

/**
 * Compact a currency symbol for display inside a narrow calendar cell
 * (AR$ → $, US$ → U$, EUR€ → €). Unknown symbols pass through unchanged.
 */
export function compactCurrencySymbol(raw?: string | null): string {
  const compact: Record<string, string> = { AR$: '$', US$: 'U$', 'EUR€': '€' };
  return compact[raw ?? ''] ?? raw ?? '';
}

/**
 * Presentation-only lookup of the price label to show for a calendar day.
 *
 * This does NOT decide which price applies — that business rule ("special overrides
 * default", dedup, tombstone removal, precedence among edited prices) is owned by the
 * server (Price.EFFECTIVE_ORDER + ProductService.getActiveSpecialDtos). The `specialPrices`
 * passed in are the already-resolved, non-overlapping override segments; here we only render
 * the one covering the date (a containment check, like blocked/rented ranges), and otherwise
 * show the product's default price. Returns null when defaultPrice is null.
 */
export function priceForDate(
  isoDate: string,
  specialPrices: readonly PriceSegment[],
  defaultPrice: number | null,
): number | null {
  for (const p of specialPrices) {
    if (p.from <= isoDate && p.to >= isoDate) {
      return p.amount;
    }
  }
  return defaultPrice;
}

/**
 * Format a numeric price for display inside a calendar cell.
 * Values < 1000 are shown as integers; larger values are abbreviated with "k".
 */
export function formatPriceLabel(amount: number): string {
  if (amount < 1000) {
    return String(Math.round(amount));
  }
  const k = amount / 1000;
  if (k >= 10) {
    return Math.round(k) + 'k';
  }
  const oneDecimal = Math.round(k * 10) / 10;
  return (oneDecimal % 1 === 0 ? String(oneDecimal) : oneDecimal.toFixed(1)) + 'k';
}
