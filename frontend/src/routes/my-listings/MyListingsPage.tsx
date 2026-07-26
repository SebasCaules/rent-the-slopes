// MyListingsPage — `/my-listings`, S-F1.5 (`04 V3 §1`, `05 §S-F1.5`).
//
// Guard: USER (self). Backend: ningún `@PreAuthorize` explícito — la lista se
// scopea implícitamente al provider logueado, así que acá se fuerza
// `owner=self` SIEMPRE (nunca un `owner` arbitrario del cliente, `04 V3 §1`).
//
// Estado-en-URL: solo `page` (sin filtros propios en esta pantalla).
//
// El switch Activo/Pausado de cada card NO muta hasta confirmar en el
// `ConfirmModal` correspondiente: `onToggleStatus` solo abre el modal. Como
// `checked` está derivado 100% del estado servidor (React Query cache) y
// nunca de un `useState` local, cancelar el modal no dispara ningún request
// y el switch vuelve solo a su posición anterior en el próximo render (no
// hace falta revertir nada a mano). `UNDER_REVIEW`/`PAUSED_NO_PICKUP_SPOT`
// no tienen switch (etiqueta bloqueada, lo resuelve `ProductCard`); `DELETED`
// tampoco (spacer).
import { useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { EmptyState } from '../../components/EmptyState';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { Pagination } from '../../components/Pagination';
import { ProductCard } from '../../components/ProductCard';
import type { ProductCardStatus } from '../../components/ProductCard';
import { ConfirmModal } from '../../components/ConfirmModal';
import { Button } from '../../components/Button';
import { MyListingsInboxLink } from '../../components/MyListingsInboxLink';
import { useToast } from '../../components/ToastProvider';
import { errorPageProps } from '../../api/client';
import {
  useMyListings,
  useReportsAwaitingCount,
  useUpdateProductStatus,
  useDeleteProduct,
} from '../../api/queries/myListings';
import type { MyListingProductDto } from '../../api/queries/myListings';
import { CATEGORY_SLUG, CONDITION_SLUG, GENDER_SLUG, SIZE_SLUG, CURRENCY_SLUG } from '../../lib/domain';
import { useDocumentTitle } from '../useDocumentTitle';

type StatusModalType = 'pause' | 'activate';
type ModalState =
  | { type: StatusModalType; product: MyListingProductDto }
  | { type: 'delete'; product: MyListingProductDto }
  | null;

export function MyListingsPage() {
  useDocumentTitle('myListings.title');
  const { t } = useTranslation('myListings');
  const { t: tCommon } = useTranslation('common');
  const { t: tProductCard } = useTranslation('productCard');
  const navigate = useNavigate();
  const { show: showToast } = useToast();

  const [searchParams, setSearchParams] = useSearchParams();
  const page = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);

  const { data, isLoading, isError, error } = useMyListings(page);
  const { data: reportsAwaitingCount = 0 } = useReportsAwaitingCount();
  const updateStatus = useUpdateProductStatus();
  const deleteProduct = useDeleteProduct();

  const [modal, setModal] = useState<ModalState>(null);

  // DS-02: only the own-listings query gates `<ErrorPage>` — `reportsAwaitingCount` is an
  // auxiliary banner counter that already degrades gracefully to 0 and must not take down
  // the whole listings page if it alone fails.
  if (isError) {
    return <ErrorPage {...(errorPageProps(error) ?? { code: 500 })} />;
  }

  function handleNavigatePage(url: string): void {
    const target = new URL(url, window.location.origin);
    const targetPage = target.searchParams.get('page');
    const next = new URLSearchParams(searchParams);
    if (targetPage) {
      next.set('page', targetPage);
    }
    setSearchParams(next);
  }

  function openStatusModal(product: MyListingProductDto): void {
    setModal({ type: product.status === 'ACTIVE' ? 'pause' : 'activate', product });
  }
  function openDeleteModal(product: MyListingProductDto): void {
    setModal({ type: 'delete', product });
  }
  function closeModal(): void {
    setModal(null);
  }

  async function confirmStatusChange(): Promise<void> {
    // Guard against a double click firing two concurrent mutations before the
    // modal has a chance to close — `ConfirmModal` (shared component, out of
    // this screen's scope) has no loading/disabled prop to wire a spinner to.
    if (!modal || modal.type === 'delete' || updateStatus.isPending) {
      return;
    }
    const { type, product } = modal;
    const nextStatus = type === 'pause' ? 'PAUSED' : 'ACTIVE';
    await updateStatus.mutateAsync({ id: product.id, status: nextStatus });
    closeModal();
    showToast(t(type === 'pause' ? 'flash.statusPaused' : 'flash.statusActivated'), type === 'pause' ? 'info' : 'success');
  }

  async function confirmDelete(): Promise<void> {
    // Same double-submit guard as confirmStatusChange — see comment above.
    if (!modal || modal.type !== 'delete' || deleteProduct.isPending) {
      return;
    }
    await deleteProduct.mutateAsync(modal.product.id);
    closeModal();
    showToast(t('flash.statusDeleted'), 'warning');
  }

  const content = data?.content ?? [];
  const isEmpty = !isLoading && content.length === 0;
  const staleCount = content.filter((product) => product.stale).length;
  const countText = tCommon('catalog.count', { count: data?.totalCount ?? 0 });

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} countText={countText}>
          <MyListingsInboxLink
            to="/my-listings/reports"
            label={t('reports.entryPoint.link')}
            count={reportsAwaitingCount}
          />
        </PageHeader>

        {reportsAwaitingCount > 0 ? (
          <div className="admin-callout admin-callout--warning admin-callout--with-cta mb-4">
            <span className="admin-callout__icon" aria-hidden="true">
              <i className="bi bi-chat-left-dots" />
            </span>
            <div className="admin-callout__body">
              <p className="admin-callout__title">
                {t('reports.entryPoint.banner.title', { count: reportsAwaitingCount })}
              </p>
              <p className="admin-callout__text">{t('reports.entryPoint.banner.text')}</p>
            </div>
            <div className="d-flex align-items-center">
              <Button text={t('reports.entryPoint.banner.cta')} variant="primary" size="sm" to="/my-listings/reports" />
            </div>
          </div>
        ) : null}

        {staleCount > 0 ? (
          <div className="admin-callout admin-callout--warning mb-4">
            <span className="admin-callout__icon" aria-hidden="true">
              <i className="bi bi-exclamation-triangle" />
            </span>
            <div className="admin-callout__body">
              <p className="admin-callout__title">{t('stale.banner.title', { count: staleCount })}</p>
              <p className="admin-callout__text">{t('stale.banner.text')}</p>
            </div>
          </div>
        ) : null}

        {isLoading ? (
          <PageLoading text={t('loading')} />
        ) : isEmpty ? (
          <EmptyState
            icon="bi-bag-x"
            title={t('empty.title')}
            description={t('empty.desc')}
            ctaText={t('empty.publish')}
            ctaTo="/publish"
          />
        ) : (
          <>
            <div className="row g-4">
              {content.map((product) => (
                <div className="col-12 col-md-6 col-xl-3" key={product.id}>
                  <ProductCard
                    product={{
                      title: product.title,
                      imageUrls: product.imageIds.map((imageId) => `/api/images/${imageId}`),
                      brand: product.brand,
                      category: t(`enum.category.${CATEGORY_SLUG[product.category]}`),
                      conditionName: product.condition,
                      sizeLabel: product.size ? t(`enum.size.${SIZE_SLUG[product.size]}`) : undefined,
                      genderLabel: t(`enum.gender.${GENDER_SLUG[product.gender]}`),
                      genderSlug: GENDER_SLUG[product.gender] as 'men' | 'women' | 'unisex',
                      rating: product.rating,
                      ratingCount: product.ratingCount,
                      // ProductCardStatus omits PENDING_LOCATION (a system-managed pre-approval
                      // state never provider-settable) — falls into the spacer branch if it occurs.
                      status: product.status as ProductCardStatus,
                    }}
                    price={{
                      amount: product.effectivePrice.amount,
                      currencySymbol: t(`currencySymbol.${CURRENCY_SLUG[product.effectivePrice.currency]}`),
                    }}
                    to={`/products/${product.id}`}
                    stale={product.stale}
                    ownerActions
                    noFavorite
                    onEdit={() => navigate(`/products/${product.id}/edit`)}
                    onToggleStatus={() => openStatusModal(product)}
                    onStats={() => navigate(`/products/${product.id}/statistics`)}
                    onAvailability={() => navigate(`/products/${product.id}/availability`)}
                    onModeration={() => navigate(`/my-listings/products/${product.id}/reports`)}
                    onReplicate={() => navigate(`/products/${product.id}/replicate`)}
                    onDelete={() => openDeleteModal(product)}
                    conditionLabels={{
                      NEW: t(`enum.condition.${CONDITION_SLUG.NEW}`),
                      LIKE_NEW: t(`enum.condition.${CONDITION_SLUG.LIKE_NEW}`),
                      GOOD: t(`enum.condition.${CONDITION_SLUG.GOOD}`),
                      FAIR: t(`enum.condition.${CONDITION_SLUG.FAIR}`),
                    }}
                    editText={tProductCard('edit')}
                    viewText={tProductCard('view')}
                    prevText={tProductCard('prev')}
                    nextText={tProductCard('next')}
                    deleteText={tProductCard('delete')}
                    statsText={tProductCard('stats')}
                    availabilityText={tProductCard('availability')}
                    moderationText={tProductCard('moderation')}
                    replicateText={tProductCard('replicate')}
                    statusActiveText={tProductCard('status.active')}
                    statusPausedText={tProductCard('status.paused')}
                    statusUnderReviewText={tProductCard('status.underReview')}
                    statusNoPickupSpotText={tProductCard('status.noPickupSpot')}
                    reviewsNoneText={tProductCard('reviews.none')}
                    staleBadgeText={t('stale.badge')}
                    staleHintText={t('stale.hint')}
                    staleAriaText={t('stale.badgeAria')}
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

      {modal && modal.type !== 'delete' ? (
        <ConfirmModal
          open
          onClose={closeModal}
          onConfirm={() => void confirmStatusChange()}
          title={modal.type === 'pause' ? t('pause.title') : t('activate.title')}
          body={modal.type === 'pause' ? t('pause.body') : t('activate.body')}
          confirmText={modal.type === 'pause' ? t('pause.confirm') : t('activate.confirm')}
          cancelText={modal.type === 'pause' ? t('pause.cancel') : t('activate.cancel')}
          iconClass={modal.type === 'pause' ? 'bi bi-pause-circle' : 'bi bi-play-circle'}
          iconTone={modal.type === 'activate' ? 'success' : undefined}
        />
      ) : null}

      {modal?.type === 'delete' ? (
        <ConfirmModal
          open
          onClose={closeModal}
          onConfirm={() => void confirmDelete()}
          title={t('delete.title')}
          body={t('delete.body')}
          confirmText={t('delete.confirm')}
          cancelText={t('delete.cancel')}
          iconClass="bi bi-trash"
          iconTone="danger"
          confirmVariant="danger"
        />
      ) : null}
    </section>
  );
}
