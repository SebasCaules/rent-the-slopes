// Pure URL-state helpers for `/products` (S-F1.2) — the catalog is the canonical
// estado-en-URL screen (`04 V1 §2`): every filter/sort/page/search lives exclusively
// in `useSearchParams`, never in plain React state. This module is deliberately free
// of React so it can be unit-tested in isolation (`catalogUrlState.test.ts`) and reused
// by `CatalogPage.tsx` for both parsing (URL -> typed filters) and building (filter
// change -> next `URLSearchParams`).
//
// Param names are 1:1 with the backend contract (`01 §5` Ola 1, `_ANEXO §28`):
// `search`, `location`, `category`, `size.<categorySlug>`, `gender`, `condition`,
// `currency`, `minPrice.<currencySlug>`, `maxPrice.<currencySlug>`, `dateFrom`,
// `dateTo`, `minRating`, `orderBy`, `direction`, `page` — the exact same query string
// this module builds is what `api/queries/catalog.ts` forwards to `GET /products`.
import {
  CATALOG_ORDER_BY_SLUG,
  CATEGORY_SLUG,
  CURRENCY_SLUG,
  CatalogOrderBy,
  Category,
  Condition,
  Currency,
  Gender,
  ORDER_DIRECTION_SLUG,
  OrderDirection,
  Size,
  applicableSizesByCategory,
  catalogOrderByFromSlug,
  categoryFromSlug,
  conditionFromSlug,
  currencyFromSlug,
  effectiveCatalogOrderBy,
  genderFromSlug,
  orderDirectionFromSlug,
  sizeFromSlug,
} from '../../lib/domain';

export const DEFAULT_ORDER_BY: CatalogOrderBy = CatalogOrderBy.TITLE;
export const DEFAULT_DIRECTION: OrderDirection = OrderDirection.ASC;

const MIN_RATING_MIN = 0.5;
const MIN_RATING_MAX = 5.0;
const MIN_RATING_STEP = 0.5;
const MIN_RATING_EPSILON = 1e-9;

export interface PriceBound {
  min?: string;
  max?: string;
}

export interface CatalogFilters {
  search: string;
  /** Dynamic `Location` slugs (`GET /locations`) — not a static enum, see `lib/domain.ts`. */
  locations: string[];
  categories: Category[];
  sizesByCategory: Partial<Record<Category, Size[]>>;
  genders: Gender[];
  conditions: Condition[];
  currencies: Currency[];
  priceRange: Partial<Record<Currency, PriceBound>>;
  /** Both set or both `undefined` — a lone bound (manual URL edit) is dropped, same rule as the backend. */
  dateFrom?: string;
  dateTo?: string;
  minRating?: number;
  /** Raw `orderBy` query param — may be stale vs. `dateFrom`/`dateTo`; resolve with `effectiveCatalogOrderBy`. */
  requestedOrderBy: CatalogOrderBy;
  direction: OrderDirection;
  page: number;
}

function parseMinRating(raw: string | null): number | undefined {
  if (!raw) {
    return undefined;
  }
  const value = Number(raw);
  if (!Number.isFinite(value) || value < MIN_RATING_MIN || value > MIN_RATING_MAX) {
    return undefined;
  }
  const steps = value / MIN_RATING_STEP;
  return Math.abs(steps - Math.round(steps)) < MIN_RATING_EPSILON ? value : undefined;
}

/** Parses `useSearchParams()` into the typed catalog filter state. Unknown/malformed values are dropped, never thrown. */
export function parseCatalogFilters(params: URLSearchParams): CatalogFilters {
  const categories = params
    .getAll('category')
    .map(categoryFromSlug)
    .filter((c): c is Category => c != null);

  const sizesByCategory: Partial<Record<Category, Size[]>> = {};
  for (const category of categories) {
    const sizes = params
      .getAll(`size.${CATEGORY_SLUG[category]}`)
      .map(sizeFromSlug)
      .filter((s): s is Size => s != null);
    if (sizes.length > 0) {
      sizesByCategory[category] = sizes;
    }
  }

  const currencies = params
    .getAll('currency')
    .map(currencyFromSlug)
    .filter((c): c is Currency => c != null);

  const priceRange: Partial<Record<Currency, PriceBound>> = {};
  for (const currency of currencies) {
    const slug = CURRENCY_SLUG[currency];
    const min = params.get(`minPrice.${slug}`)?.trim() || undefined;
    const max = params.get(`maxPrice.${slug}`)?.trim() || undefined;
    if (min || max) {
      priceRange[currency] = { min, max };
    }
  }

  const dateFromRaw = params.get('dateFrom')?.trim() || undefined;
  const dateToRaw = params.get('dateTo')?.trim() || undefined;
  const bothDatesSet = !!dateFromRaw && !!dateToRaw;

  const rawPage = Number.parseInt(params.get('page') ?? '1', 10);
  const page = Number.isFinite(rawPage) && rawPage >= 1 ? rawPage : 1;

  return {
    search: params.get('search')?.trim() ?? '',
    locations: params.getAll('location').filter((slug) => slug.trim() !== ''),
    categories,
    sizesByCategory,
    genders: params
      .getAll('gender')
      .map(genderFromSlug)
      .filter((g): g is Gender => g != null),
    conditions: params
      .getAll('condition')
      .map(conditionFromSlug)
      .filter((c): c is Condition => c != null),
    currencies,
    priceRange,
    dateFrom: bothDatesSet ? dateFromRaw : undefined,
    dateTo: bothDatesSet ? dateToRaw : undefined,
    minRating: parseMinRating(params.get('minRating')),
    requestedOrderBy: catalogOrderByFromSlug(params.get('orderBy') ?? '') ?? DEFAULT_ORDER_BY,
    direction: orderDirectionFromSlug(params.get('direction') ?? '') ?? DEFAULT_DIRECTION,
    page,
  };
}

export function hasActiveFilters(filters: CatalogFilters): boolean {
  return (
    filters.locations.length > 0 ||
    filters.categories.length > 0 ||
    filters.genders.length > 0 ||
    filters.conditions.length > 0 ||
    filters.currencies.length > 0 ||
    filters.minRating != null ||
    (filters.dateFrom != null && filters.dateTo != null)
  );
}

/** The value the sort `<Select>` must show — the *effective* sort, not the raw (possibly stale) query param. */
export function effectiveSortValue(filters: CatalogFilters): string {
  const hasDateRange = filters.dateFrom != null && filters.dateTo != null;
  const effective = effectiveCatalogOrderBy(filters.requestedOrderBy, hasDateRange) ?? DEFAULT_ORDER_BY;
  return sortOptionValue(effective, filters.direction);
}

export function sortOptionValue(orderBy: CatalogOrderBy, direction: OrderDirection): string {
  return `${CATALOG_ORDER_BY_SLUG[orderBy]}-${ORDER_DIRECTION_SLUG[direction]}`;
}

export interface SortOption {
  orderBy: CatalogOrderBy;
  direction: OrderDirection;
}

/**
 * Mirrors `CatalogController.buildSortOptionsMap` (same order): TITLE, CONDITION, then
 * PRICE *or* TOTAL_PRICE depending on `hasDateRange` (never both), then RATING (desc first).
 */
export function catalogSortOptions(hasDateRange: boolean): SortOption[] {
  const priceOrderBy = hasDateRange ? CatalogOrderBy.TOTAL_PRICE : CatalogOrderBy.PRICE;
  return [
    { orderBy: CatalogOrderBy.TITLE, direction: OrderDirection.ASC },
    { orderBy: CatalogOrderBy.TITLE, direction: OrderDirection.DESC },
    { orderBy: CatalogOrderBy.CONDITION, direction: OrderDirection.ASC },
    { orderBy: CatalogOrderBy.CONDITION, direction: OrderDirection.DESC },
    { orderBy: priceOrderBy, direction: OrderDirection.ASC },
    { orderBy: priceOrderBy, direction: OrderDirection.DESC },
    { orderBy: CatalogOrderBy.RATING, direction: OrderDirection.DESC },
    { orderBy: CatalogOrderBy.RATING, direction: OrderDirection.ASC },
  ];
}

// ---------------------------------------------------------------------------
// Builders — each takes the current `URLSearchParams` and returns the NEXT one.
// Never mutate the input (React Router treats `searchParams` as a snapshot).
// ---------------------------------------------------------------------------

/** Sets `page=1` — every filter/search change resets pagination (`docs/pagination-and-search.md`). */
export function withPageReset(params: URLSearchParams): URLSearchParams {
  const next = new URLSearchParams(params);
  next.set('page', '1');
  return next;
}

export function setPage(params: URLSearchParams, page: number): URLSearchParams {
  const next = new URLSearchParams(params);
  next.set('page', String(page));
  return next;
}

/** Adds/removes one value from a repeated (multi-value) query param, preserving the rest untouched. */
export function toggleMultiValue(
  params: URLSearchParams,
  name: string,
  value: string,
  checked: boolean,
): URLSearchParams {
  const next = new URLSearchParams(params);
  const remaining = next.getAll(name).filter((v) => v !== value);
  next.delete(name);
  remaining.forEach((v) => next.append(name, v));
  if (checked) {
    next.append(name, value);
  }
  return next;
}

/** Drops every `size.<categorySlug>` value — called when its parent category gets unchecked. */
export function clearCategorySizes(params: URLSearchParams, categorySlug: string): URLSearchParams {
  const next = new URLSearchParams(params);
  next.delete(`size.${categorySlug}`);
  return next;
}

/** Drops both price bounds for a currency — called when that currency gets unchecked. */
export function clearCurrencyPriceRange(params: URLSearchParams, currencySlug: string): URLSearchParams {
  const next = new URLSearchParams(params);
  next.delete(`minPrice.${currencySlug}`);
  next.delete(`maxPrice.${currencySlug}`);
  return next;
}

export function setPriceBound(
  params: URLSearchParams,
  currencySlug: string,
  bound: 'min' | 'max',
  value: string,
): URLSearchParams {
  const next = new URLSearchParams(params);
  const key = `${bound === 'min' ? 'minPrice' : 'maxPrice'}.${currencySlug}`;
  const trimmed = value.trim();
  if (trimmed === '') {
    next.delete(key);
  } else {
    next.set(key, trimmed);
  }
  return next;
}

/** Both bounds together — `undefined`/`undefined` clears the filter, matching the picker's atomic apply. */
export function setDateRange(params: URLSearchParams, from: string | undefined, to: string | undefined): URLSearchParams {
  const next = new URLSearchParams(params);
  if (from && to) {
    next.set('dateFrom', from);
    next.set('dateTo', to);
  } else {
    next.delete('dateFrom');
    next.delete('dateTo');
  }
  return next;
}

export function setMinRating(params: URLSearchParams, value: number | undefined): URLSearchParams {
  const next = new URLSearchParams(params);
  if (value != null) {
    next.set('minRating', String(value));
  } else {
    next.delete('minRating');
  }
  return next;
}

export function setSearchQuery(params: URLSearchParams, value: string): URLSearchParams {
  const next = new URLSearchParams(params);
  const trimmed = value.trim();
  if (trimmed) {
    next.set('search', trimmed);
  } else {
    next.delete('search');
  }
  return next;
}

/**
 * Sort `<Select>` posts a combined `"{orderBySlug}-{directionSlug}"` value, split on the
 * LAST `-` because `total-price` already contains one (`04 V1 §2`, same rule as `catalog.jsp`'s
 * inline script). Sort changes do NOT reset `page` — the JSP doesn't either.
 */
export function setSort(params: URLSearchParams, combinedValue: string): URLSearchParams {
  const next = new URLSearchParams(params);
  const separatorIndex = combinedValue.lastIndexOf('-');
  if (separatorIndex < 0) {
    return next;
  }
  next.set('orderBy', combinedValue.slice(0, separatorIndex));
  next.set('direction', combinedValue.slice(separatorIndex + 1));
  return next;
}

/** "Limpiar filtros" chip: keeps only `search` + the current sort (mirrors `catalog.jsp`'s `clearFiltersUrl`). */
export function clearFilters(params: URLSearchParams): URLSearchParams {
  const next = new URLSearchParams();
  const search = params.get('search');
  if (search) {
    next.set('search', search);
  }
  next.set('orderBy', params.get('orderBy') ?? CATALOG_ORDER_BY_SLUG[DEFAULT_ORDER_BY]);
  next.set('direction', params.get('direction') ?? ORDER_DIRECTION_SLUG[DEFAULT_DIRECTION]);
  return next;
}

/** Category checkbox handler: toggles it and — on uncheck — clears its nested size filters, then resets `page`. */
export function toggleCategory(params: URLSearchParams, categorySlug: string, checked: boolean): URLSearchParams {
  let next = toggleMultiValue(params, 'category', categorySlug, checked);
  if (!checked) {
    next = clearCategorySizes(next, categorySlug);
  }
  return withPageReset(next);
}

/** Currency checkbox handler: toggles it and — on uncheck — clears its price range, then resets `page`. */
export function toggleCurrency(params: URLSearchParams, currencySlug: string, checked: boolean): URLSearchParams {
  let next = toggleMultiValue(params, 'currency', currencySlug, checked);
  if (!checked) {
    next = clearCurrencyPriceRange(next, currencySlug);
  }
  return withPageReset(next);
}

/** Every applicable size for a category still checked in the current URL (used to render the nested size checkboxes). */
export function applicableSizes(category: Category): Size[] {
  return applicableSizesByCategory[category];
}
