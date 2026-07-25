import { describe, expect, it } from 'vitest';
import { Category, CatalogOrderBy, Currency, OrderDirection } from '../../lib/domain';
import {
  catalogSortOptions,
  clearCategorySizes,
  clearCurrencyPriceRange,
  clearFilters,
  effectiveSortValue,
  hasActiveFilters,
  parseCatalogFilters,
  setDateRange,
  setMinRating,
  setPage,
  setPriceBound,
  setSearchQuery,
  setSort,
  sortOptionValue,
  toggleCategory,
  toggleCurrency,
  toggleMultiValue,
  withPageReset,
} from './catalogUrlState';

function params(query: string): URLSearchParams {
  return new URLSearchParams(query);
}

describe('parseCatalogFilters', () => {
  it('parses every filter dimension from a fully-populated query string, reproducing the exact view', () => {
    const search = params(
      'search=skis&location=bariloche&location=ushuaia&category=jacket&size.jacket=m&size.jacket=l' +
        '&category=skis&gender=women&condition=good&currency=usd&minPrice.usd=10&maxPrice.usd=50' +
        '&dateFrom=2026-08-01&dateTo=2026-08-05&minRating=3.5&orderBy=rating&direction=desc&page=2',
    );

    const filters = parseCatalogFilters(search);

    expect(filters.search).toBe('skis');
    expect(filters.locations).toEqual(['bariloche', 'ushuaia']);
    expect(filters.categories).toEqual([Category.JACKET, Category.SKIS]);
    expect(filters.sizesByCategory[Category.JACKET]).toEqual(['M', 'L']);
    expect(filters.genders).toEqual(['WOMEN']);
    expect(filters.conditions).toEqual(['GOOD']);
    expect(filters.currencies).toEqual(['USD']);
    expect(filters.priceRange.USD).toEqual({ min: '10', max: '50' });
    expect(filters.dateFrom).toBe('2026-08-01');
    expect(filters.dateTo).toBe('2026-08-05');
    expect(filters.minRating).toBe(3.5);
    expect(filters.requestedOrderBy).toBe(CatalogOrderBy.RATING);
    expect(filters.direction).toBe(OrderDirection.DESC);
    expect(filters.page).toBe(2);
  });

  it('drops a lone dateFrom/dateTo bound (manual URL edit) instead of treating it as a valid filter', () => {
    const onlyFrom = parseCatalogFilters(params('dateFrom=2026-08-01'));
    expect(onlyFrom.dateFrom).toBeUndefined();
    expect(onlyFrom.dateTo).toBeUndefined();

    const onlyTo = parseCatalogFilters(params('dateTo=2026-08-05'));
    expect(onlyTo.dateFrom).toBeUndefined();
    expect(onlyTo.dateTo).toBeUndefined();
  });

  it('ignores an out-of-range or non-half-star minRating instead of applying an invalid filter', () => {
    expect(parseCatalogFilters(params('minRating=5.25')).minRating).toBeUndefined();
    expect(parseCatalogFilters(params('minRating=0')).minRating).toBeUndefined();
    expect(parseCatalogFilters(params('minRating=5.5')).minRating).toBeUndefined();
    expect(parseCatalogFilters(params('minRating=abc')).minRating).toBeUndefined();
    expect(parseCatalogFilters(params('minRating=4')).minRating).toBe(4);
  });

  it('ignores an unknown category/gender/condition/currency slug instead of 500ing', () => {
    const filters = parseCatalogFilters(params('category=not-a-category&gender=alien&currency=btc'));
    expect(filters.categories).toEqual([]);
    expect(filters.genders).toEqual([]);
    expect(filters.currencies).toEqual([]);
  });

  it('defaults to page 1 and TITLE/ASC when the params are absent', () => {
    const filters = parseCatalogFilters(params(''));
    expect(filters.page).toBe(1);
    expect(filters.requestedOrderBy).toBe(CatalogOrderBy.TITLE);
    expect(filters.direction).toBe(OrderDirection.ASC);
  });
});

describe('hasActiveFilters', () => {
  it('is false with only search + sort + page set', () => {
    const filters = parseCatalogFilters(params('search=skis&orderBy=title&direction=asc&page=3'));
    expect(hasActiveFilters(filters)).toBe(false);
  });

  it('is true when any real filter is active', () => {
    expect(hasActiveFilters(parseCatalogFilters(params('category=jacket')))).toBe(true);
    expect(hasActiveFilters(parseCatalogFilters(params('minRating=3')))).toBe(true);
    expect(hasActiveFilters(parseCatalogFilters(params('dateFrom=2026-08-01&dateTo=2026-08-05')))).toBe(true);
  });
});

describe('effectiveSortValue + catalogSortOptions', () => {
  it('swaps a stale PRICE sort to TOTAL_PRICE once a date range becomes active', () => {
    const filters = parseCatalogFilters(
      params('orderBy=price&direction=asc&dateFrom=2026-08-01&dateTo=2026-08-05'),
    );
    expect(effectiveSortValue(filters)).toBe('total-price-asc');
  });

  it('swaps a stale TOTAL_PRICE sort back to PRICE once the date range is cleared', () => {
    const filters = parseCatalogFilters(params('orderBy=total-price&direction=desc'));
    expect(effectiveSortValue(filters)).toBe('price-desc');
  });

  it('offers PRICE, never TOTAL_PRICE, when there is no date range', () => {
    const options = catalogSortOptions(false);
    expect(options.map((o) => o.orderBy)).not.toContain(CatalogOrderBy.TOTAL_PRICE);
    expect(options.map((o) => o.orderBy)).toContain(CatalogOrderBy.PRICE);
  });

  it('offers TOTAL_PRICE, never PRICE, once a date range is active', () => {
    const options = catalogSortOptions(true);
    expect(options.map((o) => o.orderBy)).not.toContain(CatalogOrderBy.PRICE);
    expect(options.map((o) => o.orderBy)).toContain(CatalogOrderBy.TOTAL_PRICE);
  });

  it('builds the combined value split on the LAST hyphen (total-price already contains one)', () => {
    expect(sortOptionValue(CatalogOrderBy.TOTAL_PRICE, OrderDirection.ASC)).toBe('total-price-asc');
  });
});

describe('URL builders — exact param names + page-reset rules', () => {
  it('withPageReset always sets page=1, preserving every other param', () => {
    const next = withPageReset(params('category=jacket&page=5'));
    expect(next.toString()).toBe('category=jacket&page=1');
  });

  it('setPage only touches the page param', () => {
    const next = setPage(params('category=jacket&page=1'), 3);
    expect(next.get('page')).toBe('3');
    expect(next.get('category')).toBe('jacket');
  });

  it('toggleMultiValue appends a new value and preserves param name/order', () => {
    const next = toggleMultiValue(params('location=bariloche'), 'location', 'ushuaia', true);
    expect(next.getAll('location')).toEqual(['bariloche', 'ushuaia']);
  });

  it('toggleMultiValue removes only the unchecked value, keeping the rest', () => {
    const next = toggleMultiValue(params('location=bariloche&location=ushuaia'), 'location', 'bariloche', false);
    expect(next.getAll('location')).toEqual(['ushuaia']);
  });

  it('toggleCategory resets page but does not touch unrelated categories', () => {
    const next = toggleCategory(params('category=skis&page=4'), 'jacket', true);
    expect(next.getAll('category').sort()).toEqual(['jacket', 'skis']);
    expect(next.get('page')).toBe('1');
  });

  it('unchecking a category drops its size.<slug> params (no orphans left in the URL)', () => {
    const next = toggleCategory(params('category=jacket&size.jacket=m&size.jacket=l&category=skis'), 'jacket', false);
    expect(next.getAll('category')).toEqual(['skis']);
    expect(next.getAll('size.jacket')).toEqual([]);
  });

  it('clearCategorySizes drops only the target category size params', () => {
    const next = clearCategorySizes(params('size.jacket=m&size.skis=42'), 'jacket');
    expect(next.getAll('size.jacket')).toEqual([]);
    expect(next.get('size.skis')).toBe('42');
  });

  it('unchecking a currency drops its price-range bounds (no orphaned minPrice/maxPrice)', () => {
    const next = toggleCurrency(params('currency=usd&minPrice.usd=10&maxPrice.usd=50&currency=ars'), 'usd', false);
    expect(next.getAll('currency')).toEqual(['ars']);
    expect(next.has('minPrice.usd')).toBe(false);
    expect(next.has('maxPrice.usd')).toBe(false);
  });

  it('clearCurrencyPriceRange drops only the target currency bounds', () => {
    const next = clearCurrencyPriceRange(params('minPrice.usd=10&minPrice.ars=100'), 'usd');
    expect(next.has('minPrice.usd')).toBe(false);
    expect(next.get('minPrice.ars')).toBe('100');
  });

  it('setPriceBound sets/clears one bound without touching the other', () => {
    const withMin = setPriceBound(params(''), 'usd', 'min', '10');
    expect(withMin.get('minPrice.usd')).toBe('10');

    const cleared = setPriceBound(withMin, 'usd', 'min', '   ');
    expect(cleared.has('minPrice.usd')).toBe(false);
  });

  it('setDateRange sets both bounds together and clears both together', () => {
    const set = setDateRange(params(''), '2026-08-01', '2026-08-05');
    expect(set.get('dateFrom')).toBe('2026-08-01');
    expect(set.get('dateTo')).toBe('2026-08-05');

    const cleared = setDateRange(set, undefined, undefined);
    expect(cleared.has('dateFrom')).toBe(false);
    expect(cleared.has('dateTo')).toBe(false);
  });

  it('setMinRating sets or removes the single param', () => {
    expect(setMinRating(params(''), 4).get('minRating')).toBe('4');
    expect(setMinRating(params('minRating=4'), undefined).has('minRating')).toBe(false);
  });

  it('setSearchQuery trims and removes an empty query', () => {
    expect(setSearchQuery(params(''), '  skis  ').get('search')).toBe('skis');
    expect(setSearchQuery(params('search=skis'), '   ').has('search')).toBe(false);
  });

  it('setSort splits the combined value on the LAST hyphen, not the first', () => {
    const next = setSort(params(''), 'total-price-desc');
    expect(next.get('orderBy')).toBe('total-price');
    expect(next.get('direction')).toBe('desc');
  });

  it('setSort does NOT reset the page (sort changes keep the current page, unlike every other filter)', () => {
    const next = setSort(params('page=3'), 'rating-desc');
    expect(next.get('page')).toBe('3');
  });

  it('clearFilters keeps only search + the current sort, dropping every other filter and the page', () => {
    const next = clearFilters(
      params('search=skis&category=jacket&location=bariloche&minRating=4&orderBy=rating&direction=desc&page=3'),
    );
    expect(next.get('search')).toBe('skis');
    expect(next.get('orderBy')).toBe('rating');
    expect(next.get('direction')).toBe('desc');
    expect(next.has('category')).toBe(false);
    expect(next.has('location')).toBe(false);
    expect(next.has('minRating')).toBe(false);
    expect(next.has('page')).toBe(false);
  });
});

// Sanity check that the Currency type import above is actually exercised by the parser
// (keeps the `Currency` import from silently rotting if the price-range assertions change).
describe('currency-keyed price range', () => {
  it('keys priceRange by the Currency enum, not the raw slug', () => {
    const filters = parseCatalogFilters(params('currency=eur&minPrice.eur=5'));
    const range = filters.priceRange[Currency.EUR];
    expect(range?.min).toBe('5');
  });
});
