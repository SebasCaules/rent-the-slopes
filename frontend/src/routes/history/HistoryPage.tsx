// HistoryPage — `/history`, S-F1.12 (`04 V3 §8`, `05 §S-F1.12`).
//
// Guard: USER (self) — el id sale de `getCurrentUserId()` (claim `uid` del access token),
// nunca de la URL (no existe "ver el historial de otro").
//
// Estado-en-URL: solo `page`.
//
// Patrón conexión igual que favoritos (`01 §5 Ola 1`): `GET /users/{id}/history?page=`
// devuelve una lista PAGINADA de links (`_links: {self, product}` + `lastViewedAt` propio
// de la conexión), nunca el producto embebido. Cada producto se resuelve en PARALELO con
// `GET /products/{id}` (`useHistoryProducts`, `useQueries` — nunca un loop secuencial).
//
// Un producto visto N veces aparece UNA sola vez (el backend ya hace upsert por
// usuario+producto, más reciente) — se dedupea también acá por productId como defensa
// (nunca duplicar por error de key si dos entradas llegaran a apuntar al mismo producto).
//
// El precio mostrado es el `effectivePrice` del producto resuelto — el "efectivo hoy",
// nunca uno histórico (no existe tal campo en el contrato).
//
// Formateo de fecha: mismo patrón fijo `dd/MM/yyyy HH:mm` que `pawfn:fmtDateTime` (no
// locale-aware — tampoco lo es hoy en el backend).
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { EmptyState } from '../../components/EmptyState';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { Pagination } from '../../components/Pagination';
import { ProductCard } from '../../components/ProductCard';
import type { ProductCardData } from '../../components/ProductCard';
import { useDocumentTitle } from '../useDocumentTitle';
import { errorPageProps } from '../../api/client';
import { getCurrentUserId } from '../../api/queries/users';
import { useCatalogLocations } from '../../api/queries/catalog';
import type { CatalogLocationOption, CatalogProductDto } from '../../api/queries/catalog';
import { useHistory, useHistoryProducts, productIdFromHistoryEntry } from '../../api/queries/history';
import type { HistoryEntryDto } from '../../api/queries/history';
import { CATEGORY_SLUG, CONDITION_SLUG, CURRENCY_SLUG, GENDER_SLUG, SIZE_SLUG } from '../../lib/domain';
import type { Category, Gender } from '../../lib/domain';

/** Resolves a raw backend enum name to its translated label; falls back to the raw string
 * when it doesn't match a known constant (defensive — never crashes on an unexpected value). */
function enumLabel<E extends string>(
  raw: string,
  slugMap: Record<E, string>,
  messagePrefix: string,
  t: (key: string) => string,
): string {
  const slug = Object.prototype.hasOwnProperty.call(slugMap, raw) ? slugMap[raw as E] : undefined;
  return slug ? t(`${messagePrefix}.${slug}`) : raw;
}

function locationLabel(rawLocation: string, locations: CatalogLocationOption[]): string {
  const match = locations.find(
    (location) => location.slug.toUpperCase() === rawLocation || location.city.toUpperCase() === rawLocation,
  );
  return match ? match.city : rawLocation;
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

/** `dd/MM/yyyy HH:mm`, same fixed (non-locale-aware) pattern as `pawfn:fmtDateTime`. */
function formatLastViewed(iso: string): string {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(date.getDate())}/${pad(date.getMonth() + 1)}/${date.getFullYear()} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

interface HistoryRow {
  productId: number;
  lastViewedAt: string;
}

/** Entries -> unique-by-productId rows, first occurrence wins (dedup defense — the backend
 * already upserts per user+product, this just guarantees the render never keys on a dupe). */
function toRows(entries: HistoryEntryDto[] | undefined): HistoryRow[] {
  const seen = new Set<number>();
  const rows: HistoryRow[] = [];
  for (const entry of entries ?? []) {
    const productId = productIdFromHistoryEntry(entry);
    if (productId == null || seen.has(productId)) {
      continue;
    }
    seen.add(productId);
    rows.push({ productId, lastViewedAt: entry.lastViewedAt });
  }
  return rows;
}

export function HistoryPage() {
  useDocumentTitle('myHistory.title');
  const { t } = useTranslation('history');
  const { t: tCommon } = useTranslation('common');
  const { t: tProductCard } = useTranslation('productCard');

  const [searchParams, setSearchParams] = useSearchParams();
  const page = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);

  const userId = getCurrentUserId();
  const {
    data,
    isLoading: isHistoryLoading,
    isError: isHistoryError,
    error: historyError,
  } = useHistory(userId, page);
  const { data: locations = [] } = useCatalogLocations();

  const rows = toRows(data?.content);
  const productResults = useHistoryProducts(rows.map((row) => row.productId));
  const productsById = new Map<number, CatalogProductDto>();
  rows.forEach((row, index) => {
    const resolved = productResults[index]?.data;
    if (resolved) {
      productsById.set(row.productId, resolved);
    }
  });

  // Aggregated guard (DS-02): the list query AND every per-row product resolution gate
  // `<ErrorPage>` — unlike favorites, a resolved-or-not row here has no dedicated degraded
  // state of its own, so a real failure must not be swallowed as a silently shorter list.
  const isError = isHistoryError || productResults.some((result) => result.isError);
  if (isError) {
    return <ErrorPage {...(errorPageProps(historyError) ?? { code: 500 })} />;
  }

  const isLoading = isHistoryLoading || productResults.some((result) => result.isLoading);
  const isEmpty = !isLoading && rows.length === 0;
  const countText = tCommon('catalog.count', { count: data?.totalCount ?? 0 });

  function handleNavigatePage(url: string): void {
    const target = new URL(url, window.location.origin);
    const targetPage = target.searchParams.get('page');
    const next = new URLSearchParams(searchParams);
    if (targetPage) {
      next.set('page', targetPage);
    }
    setSearchParams(next);
  }

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} countText={countText} />

        {isLoading ? (
          <PageLoading text={t('loading')} />
        ) : isEmpty ? (
          <EmptyState
            icon="bi-clock-history"
            title={t('empty.title')}
            description={t('empty.desc')}
            ctaText={t('empty.cta')}
            ctaTo="/products"
          />
        ) : (
          <>
            <div className="row g-4">
              {rows.map((row) => {
                const product = productsById.get(row.productId);
                if (!product) {
                  return null;
                }
                return (
                  <div className="col-12 col-sm-6 col-xl-3" key={row.productId}>
                    <ProductCard
                      product={toCardData(product, locations, t)}
                      price={{
                        amount: product.effectivePrice.amount,
                        currencySymbol: t(`currencySymbol.${CURRENCY_SLUG[product.effectivePrice.currency]}`),
                      }}
                      to={`/products/${row.productId}`}
                      conditionLabels={{
                        NEW: t(`enum.condition.${CONDITION_SLUG.NEW}`),
                        LIKE_NEW: t(`enum.condition.${CONDITION_SLUG.LIKE_NEW}`),
                        GOOD: t(`enum.condition.${CONDITION_SLUG.GOOD}`),
                        FAIR: t(`enum.condition.${CONDITION_SLUG.FAIR}`),
                      }}
                      viewText={tProductCard('view')}
                      prevText={tProductCard('prev')}
                      nextText={tProductCard('next')}
                      reviewsNoneText={tProductCard('reviews.none')}
                      imageAltText={(title) => tProductCard('imageAlt', { title })}
                      ratingAriaText={(score) => tProductCard('rating.aria', { score })}
                      reviewsCountText={(count) => tProductCard('reviews.count', { count })}
                    />
                    <p className="text-muted small mt-2 mb-0">
                      <i className="bi bi-clock-history me-1" aria-hidden="true" />
                      {t('lastViewed')} {formatLastViewed(row.lastViewedAt)}
                    </p>
                  </div>
                );
              })}
            </div>

            {data ? (
              <Pagination
                links={data.links}
                totalCount={data.totalCount}
                currentPage={page}
                onNavigate={handleNavigatePage}
                navAriaLabel={tCommon('pagination.nav.aria')}
                prevAriaLabel={tCommon('pagination.prev.aria')}
                nextAriaLabel={tCommon('pagination.next.aria')}
              />
            ) : null}
          </>
        )}
      </div>
    </section>
  );
}
