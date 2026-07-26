// RentManagePage — `/rents/:rentId`, S-F2.3 (`04 V4 §3`, `05 §S-F2.3`).
//
// Guard: participante de la reserva (renter o provider). Backend real: `@PreAuthorize
// ("@rentAccessHandler.canAccessAsParticipant(authentication, #rentId)")` en `GET /rents/{id}`
// — 403 si no sos ni renter ni provider de esa reserva; el componente no reimplementa el
// chequeo, solo renderiza `<ErrorPage code={403}/>` cuando el server lo devuelve.
//
// `isViewerProvider` NO viaja en el DTO (R5) — se deriva comparando `getCurrentUserId()` contra
// `renterId`/`providerId` del DTO, mismo patrón que `isOwner` en `ProductDetailPage`.
//
// Todas las transiciones usan el mismo verbo `PATCH /rents/{id}` con body distinto
// (`lib/rentActions.ts#rentActionPatchBody`, SSOT de la tabla `04 V4 §3`). Un `409` (carrera con
// el cron de expiración, doble-click, transición inválida) muestra el toast
// `error.invalidState` y NUNCA optimistic-updatea el estado local — la única fuente de verdad
// tras un `PATCH` exitoso es la respuesta 200 (`usePatchRentManage#onSuccess` -> `setQueryData`).
//
// La barra de progreso es display-only (`RentProgressStepper`, ver ese archivo) — no hay
// navegación a paneles de pasos históricos en esta iteración.
import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { H1 } from '../../components/H1';
import { H4 } from '../../components/H4';
import { P } from '../../components/P';
import { Button } from '../../components/Button';
import { EmptyState } from '../../components/EmptyState';
import { ErrorPage } from '../../components/ErrorPage';
import { Lightbox } from '../../components/Lightbox';
import { PageLoading } from '../../components/PageLoading';
import { ProductCard } from '../../components/ProductCard';
import type { ProductCardData } from '../../components/ProductCard';
import { ProductAttribute } from '../../components/ProductAttribute';
import { RentActionPanel } from '../../components/RentActionPanel';
import type { RentPaymentMethod } from '../../components/RentActionPanel';
import { RentProgressStepper } from '../../components/RentProgressStepper';
import { ReviewCard } from '../../components/ReviewCard';
import { TextInput } from '../../components/TextInput';
import { useDocumentTitle } from '../useDocumentTitle';
import { errorPageProps } from '../../api/client';
import { useRentManage, usePatchRentManage, useRentReviewByHref, useReplyToReview } from '../../api/queries/rentManage';
import { useProductDetail } from '../../api/queries/productDetail';
import { fieldError, generalError, getCurrentUserId, parseApiErrors, usePostImage } from '../../api/queries/users';
import { useToast } from '../../components/ToastProvider';
import { rentActionPatchBody } from '../../lib/rentActions';
import type { RentActionKind, RentRole } from '../../lib/rentActions';
import { cx } from '../../lib/cx';
import { isRentStatusCompleted, isRentStatusFinal, CURRENCY_SLUG } from '../../lib/domain';
import type { Currency } from '../../lib/domain';

/** `ReviewReplyForm.REPLY_MAX_LENGTH` (`webapp/.../form/ReviewReplyForm.java`). */
const REPLY_MAX_LENGTH = 500;

/** ISO `YYYY-MM-DD` -> `dd/MM/yyyy` (`pawfn:fmtDate` view-layer equivalent, `docs/views-and-jsp.md`). */
function formatDisplayDate(isoDate: string | null | undefined): string {
  // Null-safe como `pawfn:fmtDate` (docs/views-and-jsp.md): ante ausencia, ''.
  if (!isoDate) {
    return '';
  }
  const [year, month, day] = isoDate.split('-');
  return year && month && day ? `${day}/${month}/${year}` : isoDate;
}

type ReviewEmptyVariant = 'pending' | 'open' | 'closed';

export function RentManagePage() {
  const { t } = useTranslation('rentManage');
  const { t: tCommon } = useTranslation('common');
  const { t: tProductCard } = useTranslation('productCard');
  useDocumentTitle('rentManage.title');

  const { rentId: rentIdParam } = useParams<{ rentId: string }>();
  const rentId = rentIdParam ? Number(rentIdParam) : null;
  const navigate = useNavigate();
  const { show: showToast } = useToast();

  const { data: rent, isLoading, isError, error } = useRentManage(rentId);
  const patchRent = usePatchRentManage(rentId);
  const postImage = usePostImage();

  const loggedUserId = getCurrentUserId();
  const isProvider = !!rent && loggedUserId != null && loggedUserId === rent.providerId;
  const role: RentRole = isProvider ? 'provider' : 'renter';

  const { data: product } = useProductDetail(rent?.productId ?? null);
  const { data: review } = useRentReviewByHref(rent?._links.review?.href);
  const replyToReview = useReplyToReview(rent?._links.review?.href);

  const [respondedFlag, setRespondedFlag] = useState<'accepted' | 'rejected' | null>(null);
  const [proofFile, setProofFile] = useState<File | null>(null);
  const [replyText, setReplyText] = useState('');
  const [replyError, setReplyError] = useState<string | undefined>(undefined);
  // Review-photo lightbox (gallery mode, mirrors the JSP's `review-photos.js`).
  const [reviewPhotoIndex, setReviewPhotoIndex] = useState<number | null>(null);

  // `document.title` mirrors the JSP's dynamic `<title>` once the rent loads — `useDocumentTitle`
  // above only covers the generic fallback, since it can't interpolate server data.
  useEffect(() => {
    if (product) {
      document.title = `${t('title')} · ${product.title} · ${tCommon('app.name')}`;
    }
  }, [product, t, tCommon]);

  function handlePatchError(err: unknown): void {
    const message = generalError(parseApiErrors(err));
    showToast(message ?? t('error.invalidState'), 'error');
  }

  function runAction(action: RentActionKind, onOk?: () => void): void {
    patchRent.mutate(rentActionPatchBody(action), {
      onSuccess: () => onOk?.(),
      onError: handlePatchError,
    });
  }

  async function handleInitiatePayment(): Promise<void> {
    if (!proofFile) {
      return;
    }
    try {
      const imageId = await postImage.mutateAsync(proofFile);
      await patchRent.mutateAsync(rentActionPatchBody('initiatePayment', { paymentImageId: imageId }));
      setProofFile(null);
    } catch (err) {
      handlePatchError(err);
    }
  }

  function handleSubmitReply(e: FormEvent<HTMLFormElement>): void {
    e.preventDefault();
    setReplyError(undefined);
    replyToReview.mutate(replyText, {
      onSuccess: () => {
        setReplyText('');
        showToast(t('review.reply.sent.title'), 'success');
      },
      onError: (err) => {
        const errors = parseApiErrors(err);
        setReplyError(fieldError(errors, 'reply') ?? generalError(errors) ?? t('error.invalidState'));
      },
    });
  }

  if (!rentId || Number.isNaN(rentId)) {
    return <ErrorPage code={404} />;
  }

  if (isLoading) {
    return <PageLoading text={t('loading')} />;
  }

  if (isError || !rent) {
    const props = errorPageProps(error) ?? { code: 500 as const };
    return <ErrorPage {...props} />;
  }

  const currencySlug = CURRENCY_SLUG[rent.currency as Currency] ?? rent.currency.toLowerCase();
  const currencySymbol = t(`currency.symbol.${currencySlug}`);

  const productCardData: ProductCardData | null = product
    ? {
        title: product.title,
        imageUrls: product.imageIds.map((id) => `/api/images/${id}`),
        location: product.location,
      }
    : null;

  const isFinal = isRentStatusFinal(rent.status);
  const isCompleted = isRentStatusCompleted(rent.status);
  const finalizedBanner = !isProvider && rent.canReview;

  const reviewPhotoUrls = review?.photoIds.map((id) => `/api/images/${id}`) ?? [];
  const showPrevReviewPhoto = () =>
    setReviewPhotoIndex((i) => (i === null || reviewPhotoUrls.length === 0 ? i : (i - 1 + reviewPhotoUrls.length) % reviewPhotoUrls.length));
  const showNextReviewPhoto = () =>
    setReviewPhotoIndex((i) => (i === null || reviewPhotoUrls.length === 0 ? i : (i + 1) % reviewPhotoUrls.length));

  // Review section: EmptyState variant when no review exists yet, ReviewCard once it does.
  let reviewVariant: ReviewEmptyVariant;
  if (isProvider) {
    reviewVariant = !isFinal ? 'pending' : isCompleted ? 'open' : 'closed';
  } else {
    reviewVariant = rent.canReview ? 'open' : !isFinal ? 'pending' : 'closed';
  }

  return (
    <>
      {finalizedBanner ? (
        <section className="section-secondary section-secondary--compact">
          <div className="container">
            <section className="rent-finalized" role="region" aria-label={t('finalized.eyebrow')}>
              <div className="rent-finalized__seal" aria-hidden="true">
                <i className="bi bi-patch-check-fill" />
              </div>
              <div className="rent-finalized__content">
                <span className="rent-finalized__eyebrow">
                  <span className="rent-finalized__dot" aria-hidden="true" />
                  {t('finalized.eyebrow')}
                </span>
                <p className="rent-finalized__title">{t('finalized.title', { name: rent.providerFullName })}</p>
                <p className="rent-finalized__body">{t('finalized.body', { name: rent.providerFullName })}</p>
              </div>
              <Link to={`/rents/${rent.id}/review`} className="rent-finalized__cta">
                <span>{t('finalized.cta')}</span>
                <i className="bi bi-arrow-right rent-finalized__cta-arrow" aria-hidden="true" />
              </Link>
            </section>
          </div>
        </section>
      ) : null}

      <section className="section-secondary rent-manage">
        <div className="container">
          <div className="rent-manage__hero mb-4">
            <H1 text={t('title')} className="rent-manage__title mb-2" />
            <P
              text={isProvider ? t('subtitle.provider') : t('subtitle.renter')}
              color="slate-600"
              className="rent-manage__subtitle"
            />
          </div>

          <div className="row g-4">
            <div className="col-12 col-lg-8">
              {productCardData ? (
                <div className="row g-4 mb-4">
                  <div className="col-8 col-md-5 col-lg-4">
                    <ProductCard
                      product={productCardData}
                      to={`/products/${rent.productId}`}
                      noFavorite
                      prevText={tProductCard('prev')}
                      nextText={tProductCard('next')}
                      reviewsNoneText={tProductCard('reviews.none')}
                      imageAltText={(title) => tProductCard('imageAlt', { title })}
                      ratingAriaText={(score) => tProductCard('rating.aria', { score })}
                      reviewsCountText={(count) => tProductCard('reviews.count', { count })}
                    />
                  </div>
                </div>
              ) : null}

              <div className="row g-4 mb-4">
                <div className="col-12 col-md-6">
                  <H4 text={t('renter.section')} className="mb-2" />
                  <ProductAttribute iconClass="bi-person" label={t('renter.fullName')} value={rent.renterFullName} className="mb-2" />
                  <ProductAttribute iconClass="bi-envelope" label={t('renter.email')} value={rent.renterEmail} />
                </div>
                <div className="col-12 col-md-6">
                  <H4 text={t('provider.section')} className="mb-2" />
                  <ProductAttribute iconClass="bi-person" label={t('provider.fullName')} value={rent.providerFullName} className="mb-2" />
                  <ProductAttribute iconClass="bi-envelope" label={t('provider.email')} value={rent.providerEmail} className="mb-2" />
                  {rent.providerAddress ? (
                    <ProductAttribute iconClass="bi-geo-alt" label={t('provider.address')} value={rent.providerAddress} />
                  ) : null}
                </div>
              </div>

              <div className="mb-4">
                <H4 text={t('booking.section')} className="mb-2" />
                <div className="row g-2">
                  <div className="col-6 col-md-4">
                    <ProductAttribute iconClass="bi-calendar-event" label={t('booking.from')} value={formatDisplayDate(rent.from)} />
                  </div>
                  <div className="col-6 col-md-4">
                    <ProductAttribute iconClass="bi-calendar-check" label={t('booking.to')} value={formatDisplayDate(rent.to)} />
                  </div>
                  <div className="col-6 col-md-4">
                    <ProductAttribute
                      iconClass="bi-cash-stack"
                      label={t('price.total')}
                      value={`${currencySymbol}${rent.totalPrice}`}
                    />
                  </div>
                </div>
              </div>

              <div className="reserve-card rounded-3 shadow-sm p-4 mb-4">
                <RentActionPanel
                  role={role}
                  status={rent.status}
                  paymentProofImageUrl={rent.paymentImageId ? `/api/images/${rent.paymentImageId}` : undefined}
                  paymentProofIsPdf={rent.paymentProofPdf}
                  paymentMethod={rent.paymentMethod as RentPaymentMethod | undefined}
                  paymentPreference={rent.paymentPreference}
                  renterEmail={rent.renterEmail}
                  providerEmail={rent.providerEmail}
                  providerCbu={rent.providerCbu ?? undefined}
                  selectedPickupSpot={rent.selectedPickupSpot}
                  selectedPickupSpotLabelText={t('selectedPickupSpot.label')}
                  canReview={!isProvider && rent.canReview}
                  canInitiateReturn={rent.canInitiateReturn}
                  responded={respondedFlag ?? undefined}
                  onDismissResult={() => setRespondedFlag(null)}
                  onAccept={() =>
                    runAction('accept', () => {
                      if (isProvider) setRespondedFlag('accepted');
                    })
                  }
                  onReject={() =>
                    runAction('reject', () => {
                      if (isProvider) setRespondedFlag('rejected');
                    })
                  }
                  onCancel={() => runAction('cancel')}
                  onAcceptPayment={() => runAction('acceptPayment')}
                  onCancelPayment={() => runAction('cancelPayment')}
                  onMarkPaidExternally={() => runAction('markPaidCash')}
                  onInitiateReturn={() => runAction('initiateReturn')}
                  onConfirmReturn={() => runAction('confirmReturn')}
                  onUploadProof={setProofFile}
                  onInitiatePayment={() => void handleInitiatePayment()}
                  onReview={() => navigate(`/rents/${rent.id}/review`)}
                  actionInfoText={t('action.info')}
                  actionRejectText={t('action.reject')}
                  actionAcceptText={t('action.accept')}
                  actionIrreversibleText={t('action.irreversible')}
                  confirmAcceptMessageText={t('confirm.accept.message')}
                  confirmRejectMessageText={t('confirm.reject.message')}
                  ctaAcceptText={t('action.accept')}
                  ctaRejectText={t('action.reject')}
                  confirmTitleText={t('confirm.title')}
                  confirmCancelBtnText={t('confirm.cancelLabel')}
                  providerApprovedTitleText={t('provider.status.approved.title')}
                  providerApprovedBodyText={t('provider.status.approved.body')}
                  providerApprovedBodyNoCbuText={t('provider.status.approved.bodyNoCbu')}
                  actionCancelText={t('action.cancel')}
                  confirmCancelMessageText={t('confirm.cancel.message')}
                  confirmCancelCtaText={t('confirm.cancel.cta')}
                  rejectedTitleText={t('status.rejected.title')}
                  rejectedBodyText={t('status.rejected.body')}
                  providerPayPendingTitleText={t('provider.status.payment_pending.title')}
                  providerPayPendingBodyText={t('provider.status.payment_pending.body')}
                  providerPayPendingBodyCashText={t('provider.status.payment_pending.bodyCash')}
                  providerPayPendingCashTitleText={t('provider.status.payment_pending.cash.title')}
                  providerPayPendingCashBodyText={t('provider.status.payment_pending.cash.body')}
                  proofLabelText={t('payment.proof.label')}
                  proofOpenNewTabText={t('provider.proof.openInNewTab')}
                  proofZoomInText={t('provider.proof.pdf.zoomIn')}
                  proofZoomOutText={t('provider.proof.pdf.zoomOut')}
                  actionCancelPaymentText={t('action.cancelPayment')}
                  actionAcceptPaymentText={t('action.acceptPayment')}
                  confirmCancelPaymentMessageText={t('confirm.cancelPayment.message')}
                  confirmCancelPaymentCtaText={t('confirm.cancelPayment.cta')}
                  confirmAcceptPaymentMessageText={t('confirm.acceptPayment.message')}
                  confirmAcceptPaymentCtaText={t('confirm.acceptPayment.cta')}
                  providerPayAcceptedTitleText={t('provider.status.payment_accepted.title')}
                  providerPayAcceptedBodyText={t('provider.status.payment_accepted.body')}
                  providerReturnPendingTitleText={t('provider.status.return_pending.title')}
                  providerReturnPendingBodyText={t('provider.status.return_pending.body')}
                  actionConfirmReturnText={t('action.confirmReturn')}
                  confirmConfirmReturnMessageText={t('confirm.confirmReturn.message')}
                  confirmConfirmReturnCtaText={t('confirm.confirmReturn.cta')}
                  acceptanceExpiredProviderTitleText={t('status.payment_acceptance_expired.provider.title')}
                  acceptanceExpiredProviderBodyText={t('status.payment_acceptance_expired.provider.body')}
                  acceptanceExpiredRenterTitleText={t('status.payment_acceptance_expired.renter.title')}
                  acceptanceExpiredRenterBodyText={t('status.payment_acceptance_expired.renter.body')}
                  expiredTitleText={t('status.expired.title')}
                  expiredBodyText={t('status.expired.body')}
                  cancelledTitleText={t('status.cancelled.title')}
                  cancelledBodyText={t('status.cancelled.body')}
                  returnedTitleText={t('status.returned.title')}
                  returnedBodyText={t('step5.panel.returned')}
                  returnLateTitleText={t('status.returnLate.title')}
                  returnLateBodyText={t('step5.panel.return_late')}
                  renterPendingTitleText={t('renter.status.pending.title')}
                  renterPendingBodyText={t('renter.status.pending.body')}
                  renterApprovedTitleText={t('renter.status.approved.title')}
                  chooseTitleText={t('payment.choose.title')}
                  chooseBankTransferText={t('payment.choose.bankTransfer')}
                  chooseCashText={t('payment.choose.cash')}
                  renterApprovedBodyText={t('renter.status.approved.body')}
                  cbuLabelText={t('payment.cbu.label')}
                  copyCbuText={t('copy.cbu')}
                  copyEmailText={t('copy.email')}
                  proofCtaText={t('payment.proof.cta')}
                  proofHintText={t('payment.proof.hint')}
                  proofNoFileText={t('payment.proof.noFile')}
                  proofSizeErrorText={t('payment.proof.sizeError')}
                  previewAltText={t('payment.proof.preview.alt')}
                  removeImageAriaText={t('image.remove.aria')}
                  actionInitiatePaymentText={t('action.initiatePayment')}
                  renterApprovedBodyCashText={t('renter.status.approved.bodyCash')}
                  noCbuContactText={t('payment.no_cbu.contact')}
                  actionMarkPaidExternalText={t('action.markPaidExternal')}
                  confirmMarkPaidMessageText={t('confirm.markPaidExternal.message')}
                  confirmMarkPaidCtaText={t('confirm.markPaidExternal.cta')}
                  renterRejectedTitleText={t('status.rejected.renter.title')}
                  renterRejectedBodyText={t('status.rejected.renter.body')}
                  renterPayPendingTitleText={t('renter.status.payment_pending.title')}
                  renterPayPendingBodyText={t('renter.status.payment_pending.body')}
                  renterPayAcceptedTitleText={t('renter.status.payment_accepted.title')}
                  renterPayAcceptedBodyReadyText={t('renter.status.payment_accepted.body.ready')}
                  renterPayAcceptedBodyWaitingText={(date) => t('renter.status.payment_accepted.body.waiting', { date })}
                  actionInitiateReturnText={t('action.initiateReturn')}
                  confirmInitiateReturnMessageText={t('confirm.initiateReturn.message')}
                  confirmInitiateReturnCtaText={t('confirm.initiateReturn.cta')}
                  renterReturnPendingTitleText={t('renter.status.return_pending.title')}
                  renterReturnPendingBodyText={t('renter.status.return_pending.body')}
                  reviewCtaText={t('review.cta')}
                  resultAcceptedTitleText={t('result.accepted.title')}
                  resultAcceptedContactText={t('result.accepted.contact')}
                  resultRejectedTitleText={t('result.rejected.title')}
                  resultRejectedBodyText={t('result.rejected.body')}
                  confirmUnderstandText={t('confirm.understand')}
                />
              </div>

              <section
                className={cx('rent-review', 'surface-card', review ? 'rent-review--filled' : 'rent-review--empty')}
                aria-labelledby="rentReviewTitle"
              >
                <header className="rent-review__head">
                  <span className="rent-review__eyebrow">
                    <span className="rent-review__dot" aria-hidden="true" />
                    {t('review.footer.eyebrow')}
                  </span>
                  <h3 id="rentReviewTitle" className="rent-review__title">
                    {t('review.footer.title')}
                  </h3>
                </header>
                {review ? (
                  <>
                    <ReviewCard
                      createdAtText={formatDisplayDate(review.createdAt.slice(0, 10))}
                      rating={review.rating}
                      comment={review.comment}
                      photoUrls={reviewPhotoUrls}
                      reply={review.reply}
                      replyCreatedAtText={review.replyCreatedAt ? formatDisplayDate(review.replyCreatedAt.slice(0, 10)) : undefined}
                      ratingAriaText={(score) => t('review.footer.rating.aria', { score })}
                      replyLabel={t('review.reply.label')}
                      replyPostedText={(date) => t('review.reply.posted', { date })}
                      photoAltText={() => t('review.photoAlt')}
                      onPhotoClick={(index) => setReviewPhotoIndex(index)}
                    />
                    {/* `04 V4 §3` "Formularios": reviewReplyForm — only visible for the provider
                        before they've replied once (PATCH /reviews/{id} {reply}, `01 §5` ola 2). */}
                    {isProvider && !review.reply ? (
                      <form className="mt-3" onSubmit={handleSubmitReply}>
                        <TextInput
                          id="review-reply"
                          label={t('review.reply.form.label')}
                          textarea
                          rows={3}
                          maxLength={REPLY_MAX_LENGTH}
                          value={replyText}
                          onChange={(e) => setReplyText(e.target.value)}
                          placeholder={t('review.reply.placeholder')}
                          error={replyError}
                          required
                        />
                        <div className="d-flex justify-content-end mt-2">
                          <Button
                            type="submit"
                            text={t('review.reply.button')}
                            variant="primary"
                            disabled={!replyText.trim() || replyToReview.isPending}
                          />
                        </div>
                      </form>
                    ) : null}
                  </>
                ) : (
                  <EmptyState
                    icon="bi-chat-square-text"
                    title={t(`review.footer.empty.${role}.${reviewVariant}`)}
                    ctaText={reviewVariant === 'open' && !isProvider ? t('review.footer.cta') : undefined}
                    ctaTo={reviewVariant === 'open' && !isProvider ? `/rents/${rent.id}/review` : undefined}
                    compact
                  />
                )}
              </section>

              {reviewPhotoUrls.length > 0 ? (
                <Lightbox
                  mode="gallery"
                  open={reviewPhotoIndex !== null}
                  onClose={() => setReviewPhotoIndex(null)}
                  imageUrls={reviewPhotoUrls}
                  activeIndex={reviewPhotoIndex ?? 0}
                  onPrev={showPrevReviewPhoto}
                  onNext={showNextReviewPhoto}
                  alt={t('carousel.expandedAlt')}
                  prevLabel={t('carousel.prev')}
                  nextLabel={t('carousel.next')}
                  closeLabel={t('carousel.close')}
                />
              ) : null}
            </div>

            <div className="col-12 col-lg-4 d-flex rent-manage__stepper-col">
              <RentProgressStepper
                status={rent.status}
                stepLabels={
                  [
                    t('progress.step1'),
                    t('progress.step2'),
                    t('progress.step3'),
                    t('progress.step4'),
                    t('progress.step5'),
                    t('progress.step6'),
                  ] as const
                }
                ariaLabel={t('step.select.aria')}
              />
            </div>
          </div>
        </div>
      </section>
    </>
  );
}
