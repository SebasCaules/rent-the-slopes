// ProductDetailPage — `/products/:id`, S-F1.3 (`04 V1 §3`, `05 §S-F1.3`).
//
// Guard: público con una regla server-side (no un guard de rol): `GET /products/{id}` 404s a un
// visitante anónimo cuando el producto no está `ACTIVE` (sin contexto histórico que mostrar); un
// usuario autenticado (cualquiera, no solo el dueño) sí lo ve, en "modo histórico" (banner +
// datos, sin ningún CTA de reserva/favorito/reportar/admin). El componente no reimplementa esa
// regla — solo deriva `historical = product.status !== 'ACTIVE'` una vez que el 200 llegó.
//
// El precio NUNCA se calcula acá (`docs/domain-and-layering.md`): tanto el resumen de la página
// como el del modal de reserva leen `useProductQuote`. Ambos comparten el mismo estado de fechas
// (`dateRange`, levantado a este componente) — abrir el modal no "sincroniza" nada, ya está
// viendo el mismo estado, y como la key de TanStack Query incluye `from`/`to`, una respuesta
// tardía de una selección vieja nunca pisa la que corresponde a la selección actual.
import { useEffect, useMemo, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { H1 } from '../../components/H1';
import { H2 } from '../../components/H2';
import { H4 } from '../../components/H4';
import { P } from '../../components/P';
import { Button } from '../../components/Button';
import { Price } from '../../components/Price';
import { PriceSummary } from '../../components/PriceSummary';
import { ProductBadge } from '../../components/ProductBadge';
import { ProductAttributesGrid } from '../../components/ProductAttributesGrid';
import { ImageCarousel } from '../../components/ImageCarousel';
import { DateRangePicker } from '../../components/DateRangePicker';
import type { DateRangeValue } from '../../components/DateRangePicker';
import { EmptyState } from '../../components/EmptyState';
import { PageLoading } from '../../components/PageLoading';
import { Pagination } from '../../components/Pagination';
import { FeedbackModal } from '../../components/FeedbackModal';
import { ShareLinkModal } from '../../components/ShareLinkModal';
import { ErrorPage } from '../../components/ErrorPage';
import { ReviewCard } from '../../components/ReviewCard';
import { ReservationModal } from '../../components/ReservationModal';
import { ReportProductModal } from '../../components/ReportProductModal';
import { AdminProductActionsMenu } from '../../components/AdminProductActionsMenu';
import type { AdminProductStatus } from '../../components/AdminProductActionsMenu';
import { useDocumentTitle } from '../useDocumentTitle';
import { errorPageProps } from '../../api/client';
import {
  useProductDetail,
  useProductQuote,
  useCreateRent,
  useUpdateProductStatus,
  useDeleteProduct,
  useReportProduct,
  isCurrentUserAdmin,
} from '../../api/queries/productDetail';
import type { ProductStatusName } from '../../api/queries/productDetail';
import { useProductAvailability } from '../../api/queries/availability';
import { useProductReviews } from '../../api/queries/reviews';
import { useAddFavorite, useFavorites, useRemoveFavorite, isProductFavorited } from '../../api/queries/favorites';
import { fieldError, generalError, getCurrentUserId, parseApiErrors } from '../../api/queries/users';
import { useToast } from '../../components/ToastProvider';
import {
  CATEGORY_SLUG,
  CONDITION_SLUG,
  CURRENCY_SLUG,
  GENDER_SLUG,
  PRODUCT_STATUS_SLUG,
  REPORT_REASONS,
  SIZE_SLUG,
} from '../../lib/domain';
import type { Category, Condition, Currency, Gender, ProductStatus, ReportReason, Size } from '../../lib/domain';

const PICKUP_SPOTS_COLLAPSED_COUNT = 2;

function isIsoDate(value: unknown): value is string {
  return typeof value === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(value);
}

function readPersistedDates(storageKey: string): DateRangeValue | null {
  try {
    const raw = localStorage.getItem(storageKey);
    if (!raw) {
      return null;
    }
    const parsed = JSON.parse(raw) as { from?: unknown; to?: unknown };
    if (isIsoDate(parsed.from) && isIsoDate(parsed.to)) {
      return { start: parsed.from, end: parsed.to };
    }
  } catch {
    // corrupt/inaccessible storage — ignore, behave as if empty
  }
  return null;
}

type FeedbackKind = 'rentSuccess' | 'rentError' | 'reportSuccess';

/** Product detail: image carousel, calendar + server-quoted price summary, attributes, pickup spots/payment methods, reviews and the reservation/report/share flows. */
export function ProductDetailPage() {
  const { t } = useTranslation('productDetail');
  const { t: tCommon } = useTranslation('common');
  useDocumentTitle('productDetail.title');

  const { id } = useParams<{ id: string }>();
  const productId = id ? Number(id) : null;
  const [searchParams, setSearchParams] = useSearchParams();
  const reviewPage = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);
  const prefillFrom = searchParams.get('dateFrom');
  const prefillTo = searchParams.get('dateTo');

  const { data: product, isLoading, isError, error } = useProductDetail(productId);

  // `document.title` mirrors the JSP's `<title>${publication.title} — Rent The Slopes</title>`
  // once the product loads — `useDocumentTitle` above only covers the generic loading fallback,
  // since it can't interpolate dynamic (server) data.
  useEffect(() => {
    if (product) {
      document.title = `${product.title} · ${tCommon('app.name')}`;
    }
  }, [product, tCommon]);

  const { data: availability } = useProductAvailability(productId);
  const { data: reviewsPage, isError: isReviewsError } = useProductReviews(productId, reviewPage);
  const { show: showToast } = useToast();

  const loggedUserId = getCurrentUserId();
  const isAdmin = isCurrentUserAdmin();
  const isOwner = !!product && loggedUserId != null && loggedUserId === product.providerId;
  const historical = !!product && product.status !== 'ACTIVE';

  // ---- Selected rent date range: shared by the page calendar AND the reservation modal ----
  const storageKey = `paw.rent.dates.${productId ?? 'unknown'}`;
  const [dateRange, setDateRange] = useState<DateRangeValue>(() => {
    if (isIsoDate(prefillFrom) && isIsoDate(prefillTo)) {
      return { start: prefillFrom, end: prefillTo };
    }
    return readPersistedDates(storageKey) ?? {};
  });

  useEffect(() => {
    if (dateRange.start && dateRange.end) {
      localStorage.setItem(storageKey, JSON.stringify({ from: dateRange.start, to: dateRange.end }));
    } else {
      localStorage.removeItem(storageKey);
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [dateRange.start, dateRange.end]);

  const { data: quote } = useProductQuote(productId, dateRange.start, dateRange.end);

  // ---- Favorites ----
  const { data: favorites } = useFavorites(loggedUserId);
  const isFavorite = product ? isProductFavorited(favorites, product.id) : false;
  const addFavorite = useAddFavorite(loggedUserId);
  const removeFavorite = useRemoveFavorite(loggedUserId);

  function handleToggleFavorite(): void {
    if (!product) {
      return;
    }
    if (isFavorite) {
      removeFavorite.mutate(product.id, {
        onSuccess: () => showToast(t('favorite.flash.removed'), 'info'),
      });
    } else {
      addFavorite.mutate(product.id, {
        onSuccess: () => showToast(t('favorite.flash.added'), 'success'),
      });
    }
  }

  // ---- Reservation modal ----
  const [reservationOpen, setReservationOpen] = useState(false);
  const [pickupSpotId, setPickupSpotId] = useState<string | null>(null);
  const [rentDatesError, setRentDatesError] = useState<string | undefined>();
  const [rentPickupSpotError, setRentPickupSpotError] = useState<string | undefined>();
  const createRent = useCreateRent();
  const [feedback, setFeedback] = useState<FeedbackKind | null>(null);

  function effectivePickupSpotId(): number | null {
    if (!product) {
      return null;
    }
    if (product.pickupSpots.length === 1) {
      return product.pickupSpots[0].id;
    }
    return pickupSpotId ? Number(pickupSpotId) : null;
  }

  async function handleReserveSubmit(): Promise<void> {
    if (!product || !dateRange.start || !dateRange.end) {
      return;
    }
    const spotId = effectivePickupSpotId();
    setRentDatesError(undefined);
    setRentPickupSpotError(undefined);
    if (!spotId) {
      setRentPickupSpotError(t('modal.pickupSpotRequired'));
      return;
    }
    try {
      await createRent.mutateAsync({
        productId: product.id,
        startDate: dateRange.start,
        endDate: dateRange.end,
        pickupSpotId: spotId,
      });
      localStorage.removeItem(storageKey);
      setReservationOpen(false);
      setFeedback('rentSuccess');
    } catch (err) {
      const errors = parseApiErrors(err);
      const startErr = fieldError(errors, 'startDate');
      const endErr = fieldError(errors, 'endDate');
      const spotErr = fieldError(errors, 'pickupSpotId');
      if (startErr || endErr) {
        setRentDatesError(startErr ?? endErr);
      }
      if (spotErr) {
        setRentPickupSpotError(spotErr);
      }
      if (!startErr && !endErr && !spotErr) {
        setReservationOpen(false);
        setFeedback('rentError');
      }
    }
  }

  // ---- Report modal ----
  const [reportModalOpen, setReportModalOpen] = useState(false);
  const [reportReasonError, setReportReasonError] = useState<string | undefined>();
  const [reportCommentsError, setReportCommentsError] = useState<string | undefined>();
  const reportProduct = useReportProduct();

  async function handleReportConfirm(data: { reason: string; comments: string }): Promise<boolean> {
    if (!product) {
      return false;
    }
    setReportReasonError(undefined);
    setReportCommentsError(undefined);
    try {
      await reportProduct.mutateAsync({
        productId: product.id,
        reason: data.reason,
        comments: data.comments || undefined,
      });
      setReportModalOpen(false);
      setFeedback('reportSuccess');
      return true;
    } catch (err) {
      const errors = parseApiErrors(err);
      setReportReasonError(fieldError(errors, 'reason'));
      setReportCommentsError(fieldError(errors, 'comments') ?? generalError(errors));
      return false;
    }
  }

  // ---- Admin actions ----
  const updateStatus = useUpdateProductStatus(productId);
  const deleteProduct = useDeleteProduct(productId);

  // ---- Share modal ----
  const [shareOpen, setShareOpen] = useState(false);
  const shareUrl = typeof window !== 'undefined' ? `${window.location.origin}${window.location.pathname}` : '';

  // ---- Pickup spots "show more/less" ----
  const [pickupSpotsExpanded, setPickupSpotsExpanded] = useState(false);

  const reasonOptions = useMemo(
    () => REPORT_REASONS.map((reason: ReportReason) => ({ value: reason, label: t(`report.reason.${reason}`) })),
    [t],
  );

  const calendarMessages = useMemo(
    () => ({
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
    }),
    [t],
  );

  if (!productId || Number.isNaN(productId)) {
    return <ErrorPage code={404} />;
  }

  if (isLoading) {
    return <PageLoading text={t('loading')} />;
  }

  if (isError || !product) {
    const props = errorPageProps(error) ?? { code: 500 as const };
    return <ErrorPage {...props} />;
  }

  const currencySlug = CURRENCY_SLUG[product.effectivePrice.currency as Currency] ?? product.effectivePrice.currency.toLowerCase();
  const currencySymbol = t(`currency.symbol.${currencySlug}`);
  const categorySlug = CATEGORY_SLUG[product.category as Category] ?? product.category.toLowerCase();
  const conditionSlug = CONDITION_SLUG[product.condition as Condition] ?? product.condition.toLowerCase();
  const genderSlug = GENDER_SLUG[product.gender as Gender] ?? product.gender.toLowerCase();
  const sizeSlug = product.size ? (SIZE_SLUG[product.size as Size] ?? product.size.toLowerCase()) : null;

  const imageUrls = product.imageIds.map((imageId) => `/api/images/${imageId}`);
  const pickupSpots = product.pickupSpots;
  const visiblePickupSpots = pickupSpotsExpanded ? pickupSpots : pickupSpots.slice(0, PICKUP_SPOTS_COLLAPSED_COUNT);
  const overflowCount = pickupSpots.length - PICKUP_SPOTS_COLLAPSED_COUNT;

  const reservationPickupSpots = pickupSpots.map((spot) => ({
    id: spot.id,
    description: spot.description,
    availabilityFrom: spot.availabilityFrom ? spot.availabilityFrom.slice(0, 5) : null,
    availabilityTo: spot.availabilityTo ? spot.availabilityTo.slice(0, 5) : null,
  }));

  // `specialPrices` is assumed embedded on the decorated product DTO (`04 §2`); fall back to the
  // `/availability` payload if the backend only puts it there.
  const calendarSpecialPrices = product.specialPrices ?? availability?.specialPrices;

  const feedbackProps =
    feedback === 'rentSuccess'
      ? {
          iconClass: 'bi bi-send-check-fill',
          iconTone: 'success' as const,
          title: t('sent.success.title'),
          body: t('sent.success.desc'),
        }
      : feedback === 'rentError'
        ? {
            iconClass: 'bi bi-x-circle-fill',
            iconTone: 'danger' as const,
            title: t('sent.error.title'),
            body: t('sent.error.desc'),
          }
        : feedback === 'reportSuccess'
          ? {
              iconClass: 'bi bi-check-circle-fill',
              iconTone: 'success' as const,
              title: t('report.sent.title'),
              body: t('report.flash.success'),
            }
          : null;

  const reviewsContent = reviewsPage?.content ?? [];
  const reviewsTotalCount = reviewsPage?.totalCount ?? 0;
  const reviewsCountText =
    reviewsTotalCount === 1 ? t('reviews.count_one') : t('reviews.count_other', { count: reviewsTotalCount });

  return (
    <>
      {historical ? (
        <section className="section-secondary">
          <div className="container">
            <div className="alert alert-secondary d-flex align-items-start gap-2 mb-4" role="status">
              <i className="bi bi-archive flex-shrink-0 mt-1" aria-hidden="true" />
              <div>
                <strong>{t('historical.title')}</strong>
                <div className="small mb-0">{t('historical.desc')}</div>
              </div>
            </div>
          </div>
        </section>
      ) : null}

      <section className="section-secondary">
        <div className="container">
          <div className="row g-4">
            <div className="col-12 col-md-6">
              <div className="product-detail__image-wrap">
                <ImageCarousel
                  imageUrls={imageUrls}
                  mainAlt={t('carousel.mainAlt')}
                  expandedAlt={t('carousel.expandedAlt')}
                  prevLabel={t('carousel.prev')}
                  nextLabel={t('carousel.next')}
                  closeLabel={t('carousel.close')}
                />
                <ProductBadge
                  text={t(`enum.condition.${conditionSlug}`)}
                  className={`product-badge--condition-${conditionSlug} product-detail__condition`}
                />

                {isAdmin && !isOwner && !historical ? (
                  <AdminProductActionsMenu
                    status={product.status as AdminProductStatus}
                    statusLabel={t(`enum.status.${PRODUCT_STATUS_SLUG[product.status as ProductStatus] ?? product.status.toLowerCase()}`)}
                    statusModifier={PRODUCT_STATUS_SLUG[product.status as ProductStatus] ?? product.status.toLowerCase()}
                    triggerLabel={t('admin.label')}
                    pauseLabel={t('admin.action.pause')}
                    resumeLabel={t('admin.action.resume')}
                    deleteLabel={t('admin.action.delete')}
                    pauseTitle={t('admin.pause.title')}
                    pauseBody={t('admin.pause.body')}
                    pauseConfirmText={t('admin.pause.confirm')}
                    pauseCancelText={t('admin.pause.cancel')}
                    deleteTitle={t('admin.delete.title')}
                    deleteBody={t('admin.delete.body')}
                    deleteConfirmText={t('admin.delete.confirm')}
                    deleteCancelText={t('admin.delete.cancel')}
                    onPause={() => updateStatus.mutate('PAUSED' as ProductStatusName)}
                    onResume={() => updateStatus.mutate('ACTIVE' as ProductStatusName)}
                    onDelete={() => deleteProduct.mutate()}
                  />
                ) : null}
              </div>
            </div>

            <div className="col-12 col-md-6">
              <H1 text={product.title} className="publish-hero__title mb-3" />

              {!historical ? (
                <div className="product-detail__actions d-flex flex-wrap align-items-center gap-2 mb-3">
                  <button
                    type="button"
                    className="btn btn-custom btn-outline-custom btn-sm-custom product-detail__action--share"
                    onClick={() => setShareOpen(true)}
                  >
                    <i className="bi bi-share me-1" aria-hidden="true" />
                    {t('share.button')}
                  </button>

                  {loggedUserId != null && !isOwner ? (
                    <button
                      type="button"
                      className="btn btn-custom btn-outline-custom btn-sm-custom product-detail__action--fav"
                      aria-pressed={isFavorite}
                      onClick={handleToggleFavorite}
                    >
                      <i className={`bi ${isFavorite ? 'bi-heart-fill' : 'bi-heart'} me-1`} aria-hidden="true" />
                      {t(isFavorite ? 'favorite.remove' : 'favorite.add')}
                    </button>
                  ) : null}

                  {!isOwner ? (
                    loggedUserId != null ? (
                      <button
                        type="button"
                        className="btn btn-custom btn-outline-custom btn-sm-custom product-detail__action--report"
                        onClick={() => setReportModalOpen(true)}
                      >
                        <i className="bi bi-flag me-1" aria-hidden="true" />
                        {t('report.button')}
                      </button>
                    ) : (
                      <Link
                        to="/login"
                        className="btn btn-custom btn-outline-custom btn-sm-custom product-detail__action--report"
                      >
                        <i className="bi bi-flag me-1" aria-hidden="true" />
                        {t('report.button')}
                      </Link>
                    )
                  ) : null}
                </div>
              ) : null}

              <div className="d-flex justify-content-between align-items-center gap-3 mb-3">
                <div className="product-detail__location">
                  <i className="bi bi-geo-alt-fill" />
                  <span>{product.location}</span>
                </div>
                <Price amount={product.effectivePrice.amount} currencySymbol={currencySymbol} className="price--detail" />
              </div>

              {!historical ? (
                <div className="reserve-card rounded-3 shadow-sm p-3 mb-4">
                  {isOwner ? (
                    <>
                      <Button text={t('owner.edit')} variant="primary" size="lg" className="w-100 mb-2" to={`/products/${product.id}/edit`} />
                      <Button
                        text={t('owner.replicate')}
                        variant="outline"
                        size="lg"
                        className="w-100 mb-2"
                        to={`/products/${product.id}/replicate`}
                      />
                      <Button
                        text={t('pauses.manage')}
                        variant="outline"
                        size="lg"
                        className="w-100 mb-2"
                        to={`/products/${product.id}/pauses`}
                      />
                      <P text={t('selfProvider.disabled')} variant="meta" className="text-center mb-0" />
                    </>
                  ) : (
                    <>
                      <DateRangePicker
                        id="rentDateRange"
                        label={t('rentDates')}
                        placeholder={t('rentDatesPlaceholder')}
                        value={dateRange}
                        onChange={setDateRange}
                        blockedRanges={availability?.pausedRanges}
                        genericBlocked
                        defaultPrice={availability?.defaultPrice ?? product.defaultPrice.amount}
                        specialPrices={calendarSpecialPrices}
                        currencySymbol={currencySymbol}
                        messages={calendarMessages}
                        floating
                        className="mb-3"
                      />

                      {quote && quote.total > 0 ? (
                        <PriceSummary
                          label={t('total')}
                          pricePerDay={
                            quote.segments.length === 1
                              ? quote.segments[0].pricePerDay.toFixed(2)
                              : (quote.total / quote.segments.reduce((sum, seg) => sum + seg.days, 0)).toFixed(2)
                          }
                          totalDays={String(quote.segments.reduce((sum, seg) => sum + seg.days, 0))}
                          totalPrice={quote.total.toFixed(2)}
                          currencySymbol={currencySymbol}
                          perDayLabel={t('perDay')}
                          totalDaysLabel={t('totalDays')}
                          className="mb-3"
                        />
                      ) : null}

                      {loggedUserId != null ? (
                        <Button
                          text={t('requestBooking')}
                          variant="primary"
                          size="lg"
                          className="w-100 mb-2"
                          onClick={() => setReservationOpen(true)}
                        />
                      ) : (
                        <Button
                          text={t('requestBooking')}
                          variant="primary"
                          size="lg"
                          className="w-100 mb-2"
                          to={`/login?next=${encodeURIComponent(`/products/${product.id}`)}`}
                        />
                      )}

                      <P text={t('availabilityNote')} variant="meta" className="text-center mb-0" />
                    </>
                  )}
                </div>
              ) : null}

              <hr className="product-detail__divider" />

              <div className="mb-4">
                <H4 text={t('description')} className="mb-2" />
                <P text={product.description} />
              </div>

              <ProductAttributesGrid
                brand={product.brand}
                size={sizeSlug ? t(`enum.size.${sizeSlug}`) : undefined}
                category={t(`enum.category.${categorySlug}`)}
                gender={t(`enum.gender.${genderSlug}`)}
                className="mb-0"
                brandLabel={t('attr.brand')}
                sizeLabel={t('attr.size')}
                categoryLabel={t('attr.category')}
                genderLabel={t('attr.gender')}
              />

              {pickupSpots.length > 0 ? (
                <div className="product-pickup-spots mt-3">
                  <span className="product-pickup-spots__label">{t('pickupSpots.label')}</span>
                  <ul className="product-pickup-spots__list">
                    {visiblePickupSpots.map((spot, index) => (
                      <li
                        key={spot.id}
                        className={`product-attribute product-pickup-spot${index >= PICKUP_SPOTS_COLLAPSED_COUNT ? ' product-pickup-spot--overflow' : ''}`}
                      >
                        <span className="product-attribute__icon" aria-hidden="true">
                          <i className="bi bi-geo-alt-fill" />
                        </span>
                        <span className="product-attribute__text">
                          <span className="product-attribute__value">{spot.description}</span>
                          {spot.availabilityFrom ? (
                            <span className="product-attribute__label product-pickup-spot__schedule">
                              <i className="bi bi-clock" aria-hidden="true" />
                              {t('pickupSpots.schedule', {
                                from: spot.availabilityFrom.slice(0, 5),
                                to: (spot.availabilityTo ?? '').slice(0, 5),
                              })}
                            </span>
                          ) : null}
                        </span>
                      </li>
                    ))}
                  </ul>
                  {overflowCount > 0 ? (
                    <button
                      type="button"
                      className="product-pickup-spots__toggle"
                      onClick={() => setPickupSpotsExpanded((expanded) => !expanded)}
                    >
                      {pickupSpotsExpanded ? (
                        <span className="product-pickup-spots__toggle-less">
                          {t('pickupSpots.showLess')} <i className="bi bi-chevron-up" aria-hidden="true" />
                        </span>
                      ) : (
                        <span className="product-pickup-spots__toggle-more">
                          {t('pickupSpots.showMore', { count: overflowCount })} <i className="bi bi-chevron-down" aria-hidden="true" />
                        </span>
                      )}
                    </button>
                  ) : null}
                </div>
              ) : null}

              {product.paymentPreference ? (
                <div className="product-pickup-spots mt-3">
                  <span className="product-pickup-spots__label">{t('paymentMethods.label')}</span>
                  <ul className="product-pickup-spots__list product-pickup-spots__list--inline">
                    {product.paymentPreference === 'CASH' || product.paymentPreference === 'BOTH' ? (
                      <li className="product-attribute">
                        <span className="product-attribute__icon" aria-hidden="true">
                          <i className="bi bi-cash-coin" />
                        </span>
                        <span className="product-attribute__text">
                          <span className="product-attribute__value">{t('payment.cash.label')}</span>
                        </span>
                      </li>
                    ) : null}
                    {product.paymentPreference === 'BANK_TRANSFER' || product.paymentPreference === 'BOTH' ? (
                      <li className="product-attribute">
                        <span className="product-attribute__icon" aria-hidden="true">
                          <i className="bi bi-bank" />
                        </span>
                        <span className="product-attribute__text">
                          <span className="product-attribute__value">{t('payment.bankTransfer.label')}</span>
                        </span>
                      </li>
                    ) : null}
                  </ul>
                </div>
              ) : null}
            </div>
          </div>
        </div>
      </section>

      <section className="section-secondary section-secondary--compact">
        <div className="container">
          <hr className="my-4" />

          <div className="d-flex align-items-center gap-3 mb-4 flex-wrap">
            <H2 text={t('reviews.sectionTitle')} className="mb-0" />
            {product.ratingCount > 0 ? (
              <div className="review-summary">
                <span className="review-summary__stars" aria-hidden="true">
                  {[1, 2, 3, 4, 5].map((star) => (
                    <i
                      key={star}
                      className={`bi review-summary__star ${
                        product.averageRating >= star
                          ? 'bi-star-fill'
                          : product.averageRating >= star - 0.5
                            ? 'bi-star-half'
                            : 'bi-star'
                      }`}
                    />
                  ))}
                </span>
                <span className="review-summary__score">{product.averageRating.toFixed(1)}</span>
                <span className="review-summary__count">({reviewsCountText})</span>
              </div>
            ) : null}
          </div>

          {isReviewsError ? (
            // The product itself loaded fine — a failed reviews fetch must not be painted as
            // "no reviews yet" (DS-02): it's a section-scoped error, not a whole-page one, so
            // it doesn't warrant a full `ErrorPage`.
            <p role="alert">{t('reviews.loadError')}</p>
          ) : reviewsContent.length === 0 ? (
            <EmptyState icon="bi-chat-square-text" title={t('reviews.empty.title')} description={t('reviews.empty.desc')} />
          ) : (
            <>
              <div className="review-list mb-4">
                {reviewsContent.map((review) => (
                  <ReviewCard
                    key={review.id}
                    createdAtText={review.createdAt.slice(0, 10)}
                    rating={review.rating}
                    comment={review.comment}
                    photoUrls={review.photoIds.map((photoId) => `/api/images/${photoId}`)}
                    reply={review.reply}
                    replyCreatedAtText={review.replyCreatedAt?.slice(0, 10)}
                    ratingAriaText={(score) => t('reviews.ratingAria', { score })}
                    replyLabel={t('reviews.reply.label')}
                    replyPostedText={(date) => t('reviews.reply.posted', { date })}
                    photoAltText={() => t('reviews.photoAlt')}
                  />
                ))}
              </div>

              {reviewsPage ? (
                <Pagination
                  links={reviewsPage.links}
                  totalCount={reviewsPage.totalCount}
                  currentPage={reviewPage}
                  onNavigate={(url) => {
                    const target = new URL(url, window.location.origin);
                    const targetPage = target.searchParams.get('page');
                    const next = new URLSearchParams(searchParams);
                    if (targetPage) {
                      next.set('page', targetPage);
                    }
                    setSearchParams(next);
                  }}
                  navAriaLabel={tCommon('pagination.nav.aria')}
                  prevAriaLabel={tCommon('pagination.prev.aria')}
                  nextAriaLabel={tCommon('pagination.next.aria')}
                />
              ) : null}
            </>
          )}
        </div>
      </section>

      {!isOwner && !historical ? (
        <ReservationModal
          open={reservationOpen}
          onClose={() => setReservationOpen(false)}
          productTitle={product.title}
          dateRange={dateRange}
          onDateRangeChange={setDateRange}
          blockedRanges={availability?.pausedRanges}
          defaultPrice={availability?.defaultPrice ?? product.defaultPrice.amount}
          specialPrices={calendarSpecialPrices}
          currencySymbol={currencySymbol}
          calendarMessages={calendarMessages}
          pickupSpots={reservationPickupSpots}
          pickupSpotId={pickupSpotId}
          onPickupSpotChange={setPickupSpotId}
          quote={quote}
          submitting={createRent.isPending}
          serverDatesError={rentDatesError}
          serverPickupSpotError={rentPickupSpotError}
          onSubmit={() => void handleReserveSubmit()}
          title={t('modal.title')}
          subtitle={t('modal.subtitle')}
          rentDatesLabel={t('modal.rentDates')}
          rentDatesPlaceholder={t('modal.rentDatesPlaceholder')}
          datesRequiredError={t('modal.datesRequired')}
          pickupSpotLabel={t('modal.pickupSpotLabel')}
          totalLabel={t('modal.total')}
          perDayLabel={t('modal.perDay')}
          totalDaysLabel={t('modal.totalDays')}
          cancelText={t('modal.btnCancel')}
          confirmText={t('modal.btnConfirm')}
          sendingText={t('modal.sending')}
          closeLabel={t('confirmClose')}
          scheduleText={(from, to) => t('pickupSpots.schedule', { from, to })}
        />
      ) : null}

      {loggedUserId != null && !isOwner && !historical ? (
        <ReportProductModal
          open={reportModalOpen}
          onClose={() => setReportModalOpen(false)}
          reasonOptions={reasonOptions}
          submitting={reportProduct.isPending}
          reasonError={reportReasonError}
          commentsError={reportCommentsError}
          onConfirm={handleReportConfirm}
          title={t('report.modal.title')}
          intro={t('report.modal.intro')}
          reasonLabel={t('report.reason.label')}
          reasonPlaceholder={t('report.reason.placeholder')}
          commentsLabel={t('report.comments.label')}
          commentsPlaceholder={t('report.comments.placeholder')}
          submitText={t('report.submit')}
          cancelText={t('report.cancel')}
          confirmTitle={t('report.confirm.title')}
          confirmBody={t('report.confirm.body')}
          confirmConfirmText={t('report.confirm.confirmBtn')}
          confirmCancelText={t('report.confirm.cancelBtn')}
          closeLabel={t('confirmClose')}
        />
      ) : null}

      {feedbackProps ? (
        <FeedbackModal
          open
          onClose={() => setFeedback(null)}
          iconClass={feedbackProps.iconClass}
          iconTone={feedbackProps.iconTone}
          title={feedbackProps.title}
          body={feedbackProps.body}
          ctaText={t('sent.understood')}
        />
      ) : null}

      <ShareLinkModal
        open={shareOpen}
        onClose={() => setShareOpen(false)}
        shareUrl={shareUrl}
        title={t('share.modal.title')}
        subtitle={t('share.modal.subtitle')}
        copyLabel={t('share.copyBtn')}
        shareViaLabel={t('share.via')}
        whatsappAria={t('share.whatsapp.aria')}
        facebookAria={t('share.facebook.aria')}
        closeLabel={t('confirmClose')}
      />
    </>
  );
}
