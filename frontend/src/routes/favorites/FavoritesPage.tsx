// FavoritesPage — `/favorites`, S-F1.11 (`04 V3 §7`, `05 §S-F1.11`).
//
// Guard: USER (self — no hay `@PreAuthorize` en el GET porque scopea al `loggedUser`, mismo
// gap de "forzar owner=self" que `my-listings`; el id sale del claim `uid` del access token,
// `api/queries/users.ts#getCurrentUserId`, nunca de la URL).
//
// Regla HATEOAS crítica (`00 §9 R3`): `GET /users/{id}/favorites?page=` es una lista
// **paginada de links** a `/products/{id}`, no objetos `Product` completos — cada entrada se
// resuelve con un `GET /products/{id}` propio, todos en paralelo (`useFavoriteProducts`,
// `api/queries/favorites.ts`). Divergencia de performance deliberada vs. el MVC (que traía el
// `Product` embebido en una sola query) — aceptada por el contrato REST, no es un bug.
//
// El corazón siempre está en estado "favorito" (relleno) acá — no hay toggle a "agregar", solo
// a "quitar". Al quitar, la card desaparece de la lista sin esperar un refetch completo (el
// cache se patchea al toque en `useRemoveFavorite`) y se muestra el toast propio de esta
// pantalla ("quitado de favoritos"); el toast de "agregado" es responsabilidad de la pantalla
// donde se togglea el favorito (detalle de producto / catálogo), no de acá.
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { EmptyState } from '../../components/EmptyState';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { Pagination } from '../../components/Pagination';
import { ProductCard } from '../../components/ProductCard';
import type { ProductCardData } from '../../components/ProductCard';
import { useToast } from '../../components/ToastProvider';
import { errorPageProps } from '../../api/client';
import { getCurrentUserId } from '../../api/queries/users';
import { useCatalogLocations } from '../../api/queries/catalog';
import type { CatalogLocationOption, CatalogProductDto } from '../../api/queries/catalog';
import { useFavoriteProducts, useFavoritesPage, useRemoveFavorite } from '../../api/queries/favorites';
import type { FavoriteEntryDto, FavoriteProductEntry } from '../../api/queries/favorites';
import { CATEGORY_SLUG, CONDITION_SLUG, GENDER_SLUG, SIZE_SLUG, CURRENCY_SLUG, Category, Gender } from '../../lib/domain';
import { useDocumentTitle } from '../useDocumentTitle';

/** Resolves a raw backend enum name to its translated label; falls back to the raw string when it doesn't match a known constant (defensive — the fixture/test data occasionally carries a `CategoryGroup`/legacy value instead of the exact `Category`/`Gender` name, same guard as `CatalogPage.tsx`). */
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
  t: (key: string) => string,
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

export function FavoritesPage() {
  useDocumentTitle('favorites.title');
  const { t } = useTranslation('favorites');
  const { t: tCommon } = useTranslation('common');
  const { t: tProductCard } = useTranslation('productCard');
  const { show: showToast } = useToast();

  const [searchParams, setSearchParams] = useSearchParams();
  const page = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);

  const userId = getCurrentUserId();
  const { data, isLoading, isError, error } = useFavoritesPage(userId, page);
  const { data: locations = [] } = useCatalogLocations();
  const removeFavorite = useRemoveFavorite(userId);

  const entries = data?.content ?? [];
  const favoriteProducts = useFavoriteProducts(entries);

  // Only the list query gates `<ErrorPage>` (DS-02). Per-entry product resolution failures
  // (`favoriteProducts[i].isError`) are NOT aggregated here — a 404 there means "the favorited
  // product was deleted", a legitimate state already surfaced via the `unresolved` banner below,
  // not a page-level failure (see the file header comment and the dedicated done-test).
  if (isError) {
    return <ErrorPage {...(errorPageProps(error) ?? { code: 500 })} />;
  }

  const resolved = favoriteProducts.filter(
    (fp): fp is FavoriteProductEntry & { product: CatalogProductDto } => fp.product != null,
  );
  // Some connections can fail to resolve (e.g. the favorited product was deleted but the
  // favorite connection itself is still there) — `totalCount` counts connections, not
  // resolved products, so it can legitimately be higher than `resolved.length` once every
  // per-entry `GET /products/{id}` has settled. Surface that gap instead of silently
  // rendering fewer cards than the header count promises.
  const allSettled = favoriteProducts.every((fp) => !fp.isLoading);
  const unresolvedCount = allSettled ? entries.length - resolved.length : 0;

  const isEmpty = !isLoading && (data?.totalCount ?? 0) === 0;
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

  function handleRemove(entry: FavoriteEntryDto): void {
    removeFavorite.mutate(entry, {
      onSuccess: () => showToast(t('flash.removed'), 'info'),
    });
  }

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} countText={countText} />

        {isLoading ? (
          <PageLoading text={t('loading')} />
        ) : isEmpty ? (
          <EmptyState
            icon="bi-heart"
            title={t('empty.title')}
            description={t('empty.desc')}
            ctaText={t('empty.cta')}
            ctaTo="/products"
          />
        ) : (
          <>
            {unresolvedCount > 0 ? (
              <div className="alert alert-warning d-flex align-items-center gap-2 mb-3" role="alert">
                <i className="bi bi-exclamation-triangle-fill flex-shrink-0" aria-hidden="true" />
                <span>{t('unresolved', { count: unresolvedCount })}</span>
              </div>
            ) : null}

            <div className="row g-4">
              {resolved.map((fp) => (
                <div className="col-12 col-sm-6 col-md-4 col-lg-3" key={fp.productId}>
                  <ProductCard
                    product={toCardData(fp.product, locations, t)}
                    price={{
                      amount: fp.product.effectivePrice.amount,
                      currencySymbol: t(`currencySymbol.${CURRENCY_SLUG[fp.product.effectivePrice.currency]}`),
                    }}
                    to={`/products/${fp.productId}`}
                    isFavorite
                    onToggleFavorite={() => handleRemove(fp.entry)}
                    conditionLabels={{
                      NEW: t(`enum.condition.${CONDITION_SLUG.NEW}`),
                      LIKE_NEW: t(`enum.condition.${CONDITION_SLUG.LIKE_NEW}`),
                      GOOD: t(`enum.condition.${CONDITION_SLUG.GOOD}`),
                      FAIR: t(`enum.condition.${CONDITION_SLUG.FAIR}`),
                    }}
                    prevText={tProductCard('prev')}
                    nextText={tProductCard('next')}
                    favoriteAddText={tProductCard('favorite.add')}
                    favoriteRemoveText={tProductCard('favorite.remove')}
                    favoriteIndicatorText={tProductCard('favorite.indicator')}
                    reviewsNoneText={tProductCard('reviews.none')}
                    imageAltText={(title) => tProductCard('imageAlt', { title })}
                    ratingAriaText={(score) => tProductCard('rating.aria', { score })}
                    reviewsCountText={(count) => tProductCard('reviews.count', { count })}
                  />
                </div>
              ))}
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
