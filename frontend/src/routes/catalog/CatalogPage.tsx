// CatalogPage — `/products` (S-F1.2, `04 V1 §2`). THE canonical estado-en-URL screen:
// every filter, the search box, the sort and the page live exclusively in
// `useSearchParams()` — nothing here is plain React state except transient UI
// concerns (search input draft text, price-input drafts, hover preview of the
// rating widget) that always resolve back into the URL on commit. Reloading or
// pasting a URL with the full query string reproduces the exact same view.
//
// Public route: `GET /products` and `GET /locations` require no auth (`01 §5` Ola 1).
import { useEffect, useState } from 'react';
import type { ChangeEvent, FormEvent, KeyboardEvent } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { FilterPanel } from '../../components/FilterPanel';
import { FilterSection } from '../../components/FilterSection';
import { FilterCheckbox } from '../../components/FilterCheckbox';
import { SearchBar } from '../../components/SearchBar';
import { Select } from '../../components/Select';
import { DateRangePicker } from '../../components/DateRangePicker';
import type { DateRangeValue } from '../../components/DateRangePicker';
import { RatingFilterStars } from '../../components/RatingFilterStars';
import { ProductCard } from '../../components/ProductCard';
import type { ProductCardData, ProductCardRentTotal } from '../../components/ProductCard';
import { EmptyState } from '../../components/EmptyState';
import { Pagination } from '../../components/Pagination';
import { ErrorPage } from '../../components/ErrorPage';
import { cx } from '../../lib/cx';
import { useDocumentTitle } from '../useDocumentTitle';
import { errorPageProps } from '../../api/client';
import { useCatalogLocations, useCatalogProducts } from '../../api/queries/catalog';
import type { CatalogLocationOption, CatalogProductDto } from '../../api/queries/catalog';
import {
  CATALOG_ORDER_BY_SLUG,
  CATEGORIES,
  CATEGORY_SLUG,
  CONDITIONS,
  CONDITION_SLUG,
  CURRENCIES,
  CURRENCY_SLUG,
  GENDERS,
  GENDER_SLUG,
  ORDER_DIRECTION_SLUG,
  SIZE_SLUG,
} from '../../lib/domain';
import type { Category, Gender } from '../../lib/domain';
import {
  applicableSizes,
  catalogSortOptions,
  clearFilters,
  effectiveSortValue,
  hasActiveFilters,
  parseCatalogFilters,
  setDateRange,
  setMinRating,
  setPriceBound,
  setSearchQuery,
  setSort,
  sortOptionValue,
  toggleCategory,
  toggleCurrency,
  toggleMultiValue,
  withPageReset,
} from './catalogUrlState';
import type { CatalogFilters } from './catalogUrlState';

function formatDisplayDate(iso: string): string {
  const [y, m, d] = iso.split('-');
  return `${d}/${m}/${y}`;
}

function diffDaysInclusive(fromIso: string, toIso: string): number {
  const from = new Date(`${fromIso}T00:00:00`);
  const to = new Date(`${toIso}T00:00:00`);
  return Math.round((to.getTime() - from.getTime()) / 86_400_000) + 1;
}

/** Resolves a raw backend enum name to its translated label; falls back to the raw string when it doesn't match a known constant (defensive — never crashes on an unexpected value). */
function enumLabel<E extends string>(raw: string, slugMap: Record<E, string>, messagePrefix: string, t: (key: string) => string): string {
  const slug = Object.prototype.hasOwnProperty.call(slugMap, raw) ? slugMap[raw as E] : undefined;
  return slug ? t(`${messagePrefix}.${slug}`) : raw;
}

function locationLabel(rawLocation: string, locations: CatalogLocationOption[]): string {
  const match = locations.find(
    (location) => location.slug.toUpperCase() === rawLocation || location.city.toUpperCase() === rawLocation,
  );
  return match ? match.city : rawLocation;
}

interface PriceBoundInputProps {
  id: string;
  ariaLabel: string;
  placeholder: string;
  value: string | undefined;
  onCommit: (value: string) => void;
}

/** Uncontrolled-feeling number input that only commits (navigates) on blur/Enter — never on keystroke, mirrors `catalog.jsp`'s `.currency-price-range__input` `change` listener. */
function PriceBoundInput({ id, ariaLabel, placeholder, value, onCommit }: PriceBoundInputProps) {
  const [draft, setDraft] = useState(value ?? '');

  useEffect(() => {
    setDraft(value ?? '');
  }, [value]);

  const commit = () => onCommit(draft);

  const handleKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Enter') {
      event.preventDefault();
      commit();
    }
  };

  return (
    <input
      id={id}
      type="number"
      step="0.01"
      min="0.01"
      className="form-control form-control-sm currency-price-range__input"
      value={draft}
      placeholder={placeholder}
      aria-label={ariaLabel}
      onChange={(event: ChangeEvent<HTMLInputElement>) => setDraft(event.target.value)}
      onBlur={commit}
      onKeyDown={handleKeyDown}
    />
  );
}

function toCardData(
  product: CatalogProductDto,
  locations: CatalogLocationOption[],
  t: (key: string, options?: Record<string, unknown>) => string,
): ProductCardData {
  const genderKey = Object.prototype.hasOwnProperty.call(GENDER_SLUG, product.gender)
    ? (product.gender as Gender)
    : undefined;

  return {
    title: product.title,
    category: enumLabel<Category>(product.category, CATEGORY_SLUG, 'enum.category', t),
    brand: product.brand,
    conditionName: product.condition,
    imageUrls: product.imageIds.map((imageId) => `/api/images/${imageId}`),
    location: locationLabel(product.location, locations),
    rating: product.rating,
    ratingCount: product.ratingCount,
    sizeLabel: product.size
      ? enumLabel<string>(product.size, SIZE_SLUG as unknown as Record<string, string>, 'enum.size', t)
      : undefined,
    genderLabel: genderKey ? t(`enum.gender.${GENDER_SLUG[genderKey]}`) : undefined,
    genderSlug: genderKey ? (GENDER_SLUG[genderKey] as 'men' | 'women' | 'unisex') : undefined,
  };
}

function toRentTotal(
  product: CatalogProductDto,
  filters: CatalogFilters,
  rangePill: string | undefined,
  t: (key: string) => string,
): ProductCardRentTotal | undefined {
  if (!filters.dateFrom || !filters.dateTo || !product.rentTotal) {
    return undefined;
  }
  return {
    amount: product.rentTotal.amount,
    currencySymbol: t(`currencySymbol.${CURRENCY_SLUG[product.rentTotal.currency]}`),
    days: diffDaysInclusive(filters.dateFrom, filters.dateTo),
    rangePill,
  };
}

export function CatalogPage() {
  useDocumentTitle('products.title');
  const { t } = useTranslation('catalog');
  const { t: tCommon } = useTranslation('common');
  // Shared `productCard` namespace (`i18n/locales/*/productCard.json`) — reused instead of
  // duplicating ProductCard's i18n override props in this screen's own namespace, since the
  // product-detail/my-listings screens already source the same strings from it.
  const { t: tProductCard } = useTranslation('productCard');

  const [searchParams, setSearchParams] = useSearchParams();
  const filters = parseCatalogFilters(searchParams);
  const hasDateRange = filters.dateFrom != null && filters.dateTo != null;

  const [searchDraft, setSearchDraft] = useState(filters.search);
  useEffect(() => {
    setSearchDraft(filters.search);
  }, [filters.search]);

  const { data: locations = [] } = useCatalogLocations();
  const { data, isLoading, isError, error } = useCatalogProducts(searchParams);

  if (isError) {
    return <ErrorPage {...(errorPageProps(error) ?? { code: 500 })} />;
  }

  const content = data?.content ?? [];
  const isEmpty = !isLoading && content.length === 0;

  const rangePill = hasDateRange
    ? t('dateRange.pill', {
        from: formatDisplayDate(filters.dateFrom as string),
        to: formatDisplayDate(filters.dateTo as string),
        days: t('days', { count: diffDaysInclusive(filters.dateFrom as string, filters.dateTo as string) }),
      })
    : undefined;

  function handleNavigatePage(url: string): void {
    const target = new URL(url, window.location.origin);
    const targetPage = target.searchParams.get('page');
    const next = new URLSearchParams(searchParams);
    if (targetPage) {
      next.set('page', targetPage);
    }
    setSearchParams(next);
  }

  function handleSearchSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setSearchParams(withPageReset(setSearchQuery(searchParams, searchDraft)));
  }

  function handleDateChange(range: DateRangeValue): void {
    setSearchParams(withPageReset(setDateRange(searchParams, range.start, range.end)));
  }

  const sortOptions = catalogSortOptions(hasDateRange);

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader
          title={t('heading')}
          subtitle={t('subtitle')}
          countText={tCommon('catalog.count', { count: data?.totalCount ?? 0 })}
        />

        <div className="row g-4">
          <div className="col-12 col-lg-3">
            <FilterPanel title={t('filter.panelTitle')} sticky>
              {hasActiveFilters(filters) && (
                <button
                  type="button"
                  className="filter-clear-chip"
                  onClick={() => setSearchParams(clearFilters(searchParams))}
                >
                  <i className="bi bi-x-circle" aria-hidden="true" />
                  {t('filter.clear')}
                </button>
              )}

              <FilterSection
                title={t('filter.label.dateRange')}
                sectionId="dateRange"
                expanded={hasDateRange}
              >
                <DateRangePicker
                  id="catalog-date-range"
                  label={t('filter.label.dateRange')}
                  placeholder={t('calendar.placeholder')}
                  floating
                  allowSameDay
                  value={{ start: filters.dateFrom, end: filters.dateTo }}
                  onChange={handleDateChange}
                  monthNames={t('calendar.months', { returnObjects: true }) as string[]}
                  dayNames={t('calendar.days', { returnObjects: true }) as string[]}
                  messages={{
                    ariaLabel: t('calendar.ariaLabel'),
                    prevYear: t('calendar.prevYear'),
                    nextYear: t('calendar.nextYear'),
                    prevMonth: t('calendar.prevMonth'),
                    nextMonth: t('calendar.nextMonth'),
                    clear: t('calendar.clear'),
                    cleared: t('calendar.cleared'),
                    startSelected: t('calendar.startSelected'),
                    startUpdated: t('calendar.startUpdated'),
                    rangeUnavailable: t('calendar.rangeUnavailable'),
                    rangeSelected: t('calendar.rangeSelected'),
                    legendPause: t('calendar.legendPause'),
                    legendRented: t('calendar.legendRented'),
                    legendBlocked: t('calendar.legendBlocked'),
                  }}
                />
              </FilterSection>

              <FilterSection
                title={t('filter.label.location')}
                sectionId="location"
                expanded={filters.locations.length > 0}
              >
                {locations.map((location) => {
                  const checked = filters.locations.includes(location.slug);
                  return (
                    <FilterCheckbox
                      key={`${location.slug}-${checked}`}
                      text={location.city}
                      name="location"
                      value={location.slug}
                      checked={checked}
                      onChange={(event) =>
                        setSearchParams(
                          withPageReset(
                            toggleMultiValue(searchParams, 'location', location.slug, event.target.checked),
                          ),
                        )
                      }
                    />
                  );
                })}
              </FilterSection>

              <FilterSection
                title={t('filter.label.category')}
                sectionId="category"
                expanded={filters.categories.length > 0}
              >
                {CATEGORIES.map((category) => {
                  const slug = CATEGORY_SLUG[category];
                  const checked = filters.categories.includes(category);
                  const sizes = applicableSizes(category);
                  const selectedSizes = filters.sizesByCategory[category] ?? [];
                  return (
                    <div key={category}>
                      <FilterCheckbox
                        key={`${slug}-${checked}`}
                        text={t(`enum.category.${slug}`)}
                        name="category"
                        value={slug}
                        checked={checked}
                        onChange={(event) =>
                          setSearchParams(toggleCategory(searchParams, slug, event.target.checked))
                        }
                      />
                      {checked && sizes.length > 0 && (
                        <div className="filter-subblock ms-3 mt-1 mb-2">
                          <div className="filter-subblock__title small text-muted mb-1">
                            {t('filter.sizesNestedTitle')}
                          </div>
                          {sizes.map((size) => {
                            const sizeSlug = SIZE_SLUG[size];
                            const sizeChecked = selectedSizes.includes(size);
                            return (
                              <FilterCheckbox
                                key={`${slug}-${sizeSlug}-${sizeChecked}`}
                                text={t(`enum.size.${sizeSlug}`)}
                                name={`size.${slug}`}
                                value={sizeSlug}
                                checked={sizeChecked}
                                onChange={(event) =>
                                  setSearchParams(
                                    withPageReset(
                                      toggleMultiValue(
                                        searchParams,
                                        `size.${slug}`,
                                        sizeSlug,
                                        event.target.checked,
                                      ),
                                    ),
                                  )
                                }
                              />
                            );
                          })}
                        </div>
                      )}
                    </div>
                  );
                })}
              </FilterSection>

              <FilterSection
                title={t('filter.label.gender')}
                sectionId="gender"
                expanded={filters.genders.length > 0}
              >
                {GENDERS.map((gender) => {
                  const slug = GENDER_SLUG[gender];
                  const checked = filters.genders.includes(gender);
                  return (
                    <FilterCheckbox
                      key={`${slug}-${checked}`}
                      text={t(`enum.gender.${slug}`)}
                      name="gender"
                      value={slug}
                      checked={checked}
                      onChange={(event) =>
                        setSearchParams(
                          withPageReset(toggleMultiValue(searchParams, 'gender', slug, event.target.checked)),
                        )
                      }
                    />
                  );
                })}
              </FilterSection>

              <FilterSection
                title={t('filter.label.condition')}
                sectionId="condition"
                expanded={filters.conditions.length > 0}
              >
                {CONDITIONS.map((condition) => {
                  const slug = CONDITION_SLUG[condition];
                  const checked = filters.conditions.includes(condition);
                  return (
                    <FilterCheckbox
                      key={`${slug}-${checked}`}
                      text={t(`enum.condition.${slug}`)}
                      name="condition"
                      value={slug}
                      checked={checked}
                      onChange={(event) =>
                        setSearchParams(
                          withPageReset(
                            toggleMultiValue(searchParams, 'condition', slug, event.target.checked),
                          ),
                        )
                      }
                    />
                  );
                })}
              </FilterSection>

              <FilterSection
                title={t('filter.label.currency')}
                sectionId="currency"
                expanded={filters.currencies.length > 0}
              >
                <p className="filter-section__hint">{t('filter.currencyHint')}</p>
                {CURRENCIES.map((currency) => {
                  const slug = CURRENCY_SLUG[currency];
                  const checked = filters.currencies.includes(currency);
                  const bounds = filters.priceRange[currency] ?? {};
                  const currencyLabel = t(`enum.currency.${slug}`);
                  const symbol = t(`currencySymbol.${slug}`);
                  return (
                    <div key={currency}>
                      <FilterCheckbox
                        key={`${slug}-${checked}`}
                        text={currencyLabel}
                        name="currency"
                        value={slug}
                        checked={checked}
                        onChange={(event) =>
                          setSearchParams(toggleCurrency(searchParams, slug, event.target.checked))
                        }
                      />
                      <div className={cx('currency-price-range', !checked && 'd-none')} data-currency={slug}>
                        <div className="currency-price-range__row">
                          <div className="currency-price-range__field">
                            <span className="currency-price-range__symbol" aria-hidden="true">
                              {symbol}
                            </span>
                            <PriceBoundInput
                              id={`price-min-${slug}`}
                              ariaLabel={`${t('filter.priceRange.min')} ${currencyLabel}`}
                              placeholder={t('filter.priceRange.min')}
                              value={bounds.min}
                              onCommit={(value) =>
                                setSearchParams(
                                  withPageReset(setPriceBound(searchParams, slug, 'min', value)),
                                )
                              }
                            />
                          </div>
                          <span className="currency-price-range__sep" aria-hidden="true">
                            –
                          </span>
                          <div className="currency-price-range__field">
                            <span className="currency-price-range__symbol" aria-hidden="true">
                              {symbol}
                            </span>
                            <PriceBoundInput
                              id={`price-max-${slug}`}
                              ariaLabel={`${t('filter.priceRange.max')} ${currencyLabel}`}
                              placeholder={t('filter.priceRange.max')}
                              value={bounds.max}
                              onCommit={(value) =>
                                setSearchParams(
                                  withPageReset(setPriceBound(searchParams, slug, 'max', value)),
                                )
                              }
                            />
                          </div>
                        </div>
                      </div>
                    </div>
                  );
                })}
              </FilterSection>

              <FilterSection
                title={t('filter.label.minRating')}
                sectionId="minRating"
                expanded={filters.minRating != null}
              >
                <RatingFilterStars
                  value={filters.minRating}
                  ariaLabel={t('filter.label.minRating')}
                  anyLabel={t('filter.minRating.any')}
                  suffixLabel={t('filter.minRating.suffix')}
                  onChange={(value) =>
                    setSearchParams(withPageReset(setMinRating(searchParams, value)))
                  }
                />
              </FilterSection>
            </FilterPanel>
          </div>

          <div className="col-12 col-lg-9">
            <div className="search-bar-row">
              <div className="catalog-header">
                <div className="d-flex align-items-center gap-4">
                  <div className="flex-grow-1">
                    <SearchBar
                      key={filters.search}
                      searchValue={filters.search}
                      placeholder={t('search.placeholder')}
                      buttonText={t('search.button')}
                      onChange={(event) => setSearchDraft(event.target.value)}
                      onSubmit={handleSearchSubmit}
                    />
                  </div>

                  <Select
                    id="catalog-sort-select"
                    label={t('sort.label')}
                    value={effectiveSortValue(filters)}
                    options={sortOptions.map((option) => ({
                      value: sortOptionValue(option.orderBy, option.direction),
                      label: t(
                        `sort.${CATALOG_ORDER_BY_SLUG[option.orderBy]}.${ORDER_DIRECTION_SLUG[option.direction]}`,
                      ),
                    }))}
                    onChange={(event) => setSearchParams(setSort(searchParams, event.target.value))}
                    className="catalog-sort"
                  />
                </div>
              </div>
            </div>

            <div className="mt-3">
              {isEmpty ? (
                <EmptyState
                  icon="bi-cloud-snow"
                  title={t('empty.title')}
                  description={t('empty.desc')}
                  ctaText={t('empty.publish')}
                  ctaTo="/publish"
                />
              ) : (
                <div className="row g-4">
                  {content.map((product) => (
                    <div key={product.id} className="col-12 col-sm-6 col-lg-6 col-xl-4">
                      <ProductCard
                        product={toCardData(product, locations, t)}
                        price={{
                          amount: product.effectivePrice.amount,
                          currencySymbol: t(`currencySymbol.${CURRENCY_SLUG[product.effectivePrice.currency]}`),
                        }}
                        rentTotal={toRentTotal(product, filters, rangePill, t)}
                        to={`/products/${product.id}`}
                        // Favorites (heart toggle) are out of scope for S-F1.2 — `GET
                        // /users/{id}/favorites` is consumed by later screens, not this one.
                        noFavorite
                        prevText={tProductCard('prev')}
                        nextText={tProductCard('next')}
                        reviewsNoneText={tProductCard('reviews.none')}
                        reviewsCountText={(count) => tProductCard('reviews.count', { count })}
                        ratingAriaText={(score) => tProductCard('rating.aria', { score })}
                        imageAltText={(title) => tProductCard('imageAlt', { title })}
                        totalDaysText={(days) => t('rentTotal.days', { count: days })}
                      />
                    </div>
                  ))}
                </div>
              )}

              {data && !isEmpty ? (
                <Pagination
                  links={data.links}
                  totalCount={data.totalCount}
                  currentPage={filters.page}
                  onNavigate={handleNavigatePage}
                  navAriaLabel={tCommon('pagination.nav.aria')}
                  prevAriaLabel={tCommon('pagination.prev.aria')}
                  nextAriaLabel={tCommon('pagination.next.aria')}
                />
              ) : null}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
