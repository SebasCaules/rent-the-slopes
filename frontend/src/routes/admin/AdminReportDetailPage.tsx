// AdminReportDetailPage — S-F3.5, `/admin/reports/:reportId` (`04 V5 §6`, `05 §S-F3.5`).
//
// Guard: ADMIN (route-level `ProtectedRoute role="ADMIN"`, UX-only — `04 §1.6`). Gate
// adicional de conflicto de interés (D-21): `report.conflictOfInterest` viaja embebido en
// el `ReportDto` (vista ADMIN) — deshabilita ask/resolve en el cliente, pero el backend es
// la autoridad real (`@PreAuthorize` deniega con 403 igual si se fuerza el request).
//
// Estado-en-URL: ninguno (pantalla de detalle, sin paginación ni filtros).
//
// Hero de 4 estados (+ "ninguno"): `selectReportHero` es una función pura exportada para
// poder testear las 5 combinaciones sin renderizar el árbol completo (`05 §S-F3.5` done-test).
// Orden de precedencia igual al `c:choose` de la JSP legacy: conflicto > start > active >
// terminal > ninguno (PENDING con producto no disponible).
//
// Conversation (D-23): la lista real tiene <=2 mensajes (ADMIN, luego PROVIDER) — se
// renderiza en el orden que devuelve el server (ya ordenado por timestamp), sin asumir el
// límite en el render.
//
// Timeline (D-20): `GET /admin-actions?report={id}` ya viene acotado y ordenado newest-first
// por el server; la creación del reporte se agrega client-side como último nodo fijo (no
// viaja en esa lista, mismo patrón que `report-detail.jsp`).
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { AdminTabs } from '../../components/AdminTabs';
import { ExpandableText } from '../../components/ExpandableText';
import { ProductCard } from '../../components/ProductCard';
import type { ProductCardData } from '../../components/ProductCard';
import { Select } from '../../components/Select';
import { TextInput } from '../../components/TextInput';
import { Button } from '../../components/Button';
import { ConfirmModal } from '../../components/ConfirmModal';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { useToast } from '../../components/ToastProvider';
import { errorPageProps } from '../../api/client';
import { fieldError, generalError, parseApiErrors } from '../../api/queries/users';
import { useProductDetail } from '../../api/queries/productDetail';
import {
  ADMIN_SELECTABLE_RESOLUTIONS,
  useAskProviderQuestion,
  useReport,
  useReportConversation,
  useReportTimeline,
  useResolveReport,
  useStartReview,
} from '../../api/queries/adminReportDetail';
import type {
  AdminActionDto,
  ReportDto,
  ReportReason,
  ReportResolution,
  ReportStatus,
} from '../../api/queries/adminReportDetail';
import { useDocumentTitle } from '../useDocumentTitle';

/** Client-side gate for the ask-provider confirm modal (`05 §S-F3.5` done-test): below this
 * length the real submit runs anyway and lets the server's `@NotBlank @Size(min=10)` fail with
 * the same field error the rest of the form uses — no separate client-only error copy. */
const ASK_QUESTION_MIN_LENGTH = 10;

const STATUS_BADGE_CLASS: Record<ReportStatus, string> = {
  PENDING: 'admin-report-badge--pending',
  RESOLVED: 'admin-report-badge--resolved',
  REJECTED: 'admin-report-badge--rejected',
};

const REASON_MODIFIER: Record<ReportReason, string> = {
  INAPPROPRIATE_CONTENT: 'reason-chip--inappropriate',
  FRAUDULENT_LISTING: 'reason-chip--fraudulent',
  MISLEADING_INFO: 'reason-chip--misleading',
  PROHIBITED_ITEM: 'reason-chip--prohibited',
  SPAM_DUPLICATE: 'reason-chip--spam',
  OTHER: 'reason-chip--other',
};

export type ReportHeroVariant = 'conflict' | 'start' | 'active' | 'terminal' | null;

/**
 * Pure hero-variant selector (`05 §S-F3.5` done-test: "la lógica de selección del hero cubre
 * las 5 combinaciones de estado"). Mirrors the `c:choose` order of the legacy JSP: conflict of
 * interest wins first (regardless of product state), then start/active (both require the
 * product to still exist), then terminal (report no longer PENDING), then "no hero" (PENDING
 * with an unavailable product — nothing actionable to show).
 */
export function selectReportHero(
  report: Pick<ReportDto, 'status' | 'conflictOfInterest'>,
  productStatus: string | undefined,
): ReportHeroVariant {
  if (report.conflictOfInterest && report.status === 'PENDING') {
    return 'conflict';
  }
  if (report.status === 'PENDING' && productStatus !== undefined && productStatus !== 'UNDER_REVIEW') {
    return 'start';
  }
  if (report.status === 'PENDING' && productStatus === 'UNDER_REVIEW') {
    return 'active';
  }
  if (report.status !== 'PENDING') {
    return 'terminal';
  }
  return null;
}

/** `dd/MM/yyyy HH:mm`, same fixed (non-locale-aware) pattern as `pawfn:fmtDateTime` (`docs/views-and-jsp.md`). */
function formatDateTime(iso: string): string {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(date.getDate())}/${pad(date.getMonth() + 1)}/${date.getFullYear()} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

function timelineItemClass(actionType: AdminActionDto['actionType']): string | undefined {
  if (actionType === 'REPORT_RESOLVED' || actionType === 'PRODUCT_RESUMED' || actionType === 'USER_REACTIVATED') {
    return 'admin-timeline__item--resolved';
  }
  if (actionType === 'REPORT_REJECTED' || actionType === 'PRODUCT_PAUSED') {
    return 'admin-timeline__item--rejected';
  }
  if (actionType === 'PRODUCT_DELETED' || actionType === 'USER_DEACTIVATED') {
    return 'admin-timeline__item--danger';
  }
  return undefined;
}

export function AdminReportDetailPage() {
  useDocumentTitle('adminReportDetail.title');
  const { t } = useTranslation('adminReportDetail');
  const { t: tCommon } = useTranslation('common');
  const { t: tProductCard } = useTranslation('productCard');
  const { show: showToast } = useToast();
  const params = useParams<{ reportId: string }>();
  const reportId = params.reportId ? Number(params.reportId) : NaN;

  const [resolution, setResolution] = useState<'' | ReportResolution>('');
  const [resolveReason, setResolveReason] = useState('');
  const [askQuestion, setAskQuestion] = useState('');
  const [confirmAskOpen, setConfirmAskOpen] = useState(false);
  const [resolveErrors, setResolveErrors] = useState<{ resolution?: string; reason?: string; general?: string }>({});
  const [askError, setAskError] = useState<string | undefined>(undefined);

  const validReportId = Number.isFinite(reportId) ? reportId : null;
  const { data: report, isLoading, isError, error } = useReport(validReportId);
  const { data: conversation } = useReportConversation(validReportId);
  const { data: timeline } = useReportTimeline(validReportId);
  const {
    data: product,
    isLoading: productLoading,
    isError: productError,
  } = useProductDetail(report?.productId ?? null);

  const resolveMutation = useResolveReport(validReportId);
  const startReviewMutation = useStartReview(report?.productId ?? null, validReportId);
  const askMutation = useAskProviderQuestion(validReportId);

  if (!validReportId) {
    return <ErrorPage code={404} />;
  }

  if (isLoading) {
    return <PageLoading text={t('loading')} />;
  }

  if (isError || !report) {
    const props = errorPageProps(error) ?? { code: 500 as const };
    return <ErrorPage {...props} />;
  }

  const productAvailable = !productLoading && !productError && !!product;
  const hero = selectReportHero(report, productAvailable ? product?.status : undefined);
  const conflict = !!report.conflictOfInterest;
  const isPending = report.status === 'PENDING';

  async function handleResolveSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (!resolution) {
      return;
    }
    setResolveErrors({});
    try {
      await resolveMutation.mutateAsync({ resolution, reason: resolveReason.trim() || undefined });
      showToast(
        t(resolution === 'NO_ACTION' ? 'flash.rejected' : 'flash.resolved', { id: validReportId }),
        'success',
      );
    } catch (err) {
      const errors = parseApiErrors(err);
      setResolveErrors({
        resolution: fieldError(errors, 'resolution'),
        reason: fieldError(errors, 'reason'),
        general: generalError(errors),
      });
    }
  }

  function submitAskQuestion(): void {
    setAskError(undefined);
    askMutation.mutate(askQuestion, {
      onSuccess: () => {
        setAskQuestion('');
        setConfirmAskOpen(false);
        showToast(t('flash.questionSent', { id: validReportId }), 'success');
      },
      onError: (err) => {
        const errors = parseApiErrors(err);
        setAskError(fieldError(errors, 'text') ?? fieldError(errors, 'question') ?? generalError(errors));
      },
    });
  }

  function handleAskClick(): void {
    if (askQuestion.trim().length < ASK_QUESTION_MIN_LENGTH) {
      // Let the real submit run so the server's own validation message renders — same
      // path as every other field error on this page (05 §S-F3.5 done-test).
      submitAskQuestion();
      return;
    }
    setConfirmAskOpen(true);
  }

  const productCardData: ProductCardData | null = product
    ? {
        title: product.title,
        imageUrls: product.imageIds.map((imageId) => `/api/images/${imageId}`),
        location: product.location,
        rating: product.rating,
        ratingCount: product.ratingCount,
      }
    : null;

  const showConversation = report.hasAdminQuestion;
  const showAskProvider = isPending && !report.hasAdminQuestion && productAvailable;
  const showResolve = isPending;
  const providerMessage = conversation?.find((m) => m.author === 'PROVIDER');
  const adminMessage = conversation?.find((m) => m.author === 'ADMIN');

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader
          title={t('title', { id: report.id })}
          backHref="/admin/reports"
          backText={t('back')}
          className="admin-header"
        />

        <AdminTabs
          active="reports"
          ariaLabel={tCommon('adminTabs.aria')}
          labels={{
            users: tCommon('adminTabs.users'),
            products: tCommon('adminTabs.products'),
            reports: tCommon('adminTabs.reports'),
            actions: tCommon('adminTabs.actions'),
            locations: tCommon('adminTabs.locations'),
          }}
          reportsDotAriaLabel={tCommon('adminTabs.notificationReports')}
          locationsDotAriaLabel={tCommon('adminTabs.notificationLocations')}
        />

        {/* ============ HERO ============ */}
        {hero === 'conflict' ? (
          <div className="report-hero report-hero--conflict" data-testid="report-hero-conflict">
            <div className="report-hero__icon" aria-hidden="true">
              <i className="bi bi-shield-slash" />
            </div>
            <div className="report-hero__content">
              <p className="report-hero__title">{t('conflict.title')}</p>
              <p className="report-hero__text">{t('conflict.text')}</p>
            </div>
          </div>
        ) : hero === 'start' ? (
          <div className="report-hero report-hero--start" data-testid="report-hero-start">
            <div className="report-hero__icon" aria-hidden="true">
              <i className="bi bi-shield-exclamation" />
            </div>
            <div className="report-hero__content">
              <p className="report-hero__title">{t('hero.start.title')}</p>
              <p className="report-hero__text">{t('hero.start.text')}</p>
            </div>
            <div className="report-hero__actions">
              <Button
                text={t('hero.start.cta')}
                variant="primary"
                size="md"
                disabled={startReviewMutation.isPending}
                onClick={() =>
                  startReviewMutation.mutate(undefined, {
                    onSuccess: () => showToast(t('flash.reviewStarted', { id: report.productId }), 'info'),
                  })
                }
              />
            </div>
          </div>
        ) : hero === 'active' ? (
          <div className="report-hero report-hero--active" data-testid="report-hero-active">
            <div className="report-hero__icon" aria-hidden="true">
              <i className="bi bi-shield-lock" />
            </div>
            <div className="report-hero__content">
              <p className="report-hero__title">{t('hero.active.title')}</p>
              <p className="report-hero__text">{t('hero.active.text')}</p>
            </div>
            <div className="report-hero__actions">
              <Button text={t('hero.active.cta')} variant="primary" size="md" href="#resolve-section" />
            </div>
          </div>
        ) : hero === 'terminal' ? (
          <div className="report-hero report-hero--terminal" data-testid="report-hero-terminal">
            <div className="report-hero__icon" aria-hidden="true">
              <i className="bi bi-check2-circle" />
            </div>
            <div className="report-hero__content">
              <p className="report-hero__title">{t('hero.terminal.title')}</p>
              <p className="report-hero__text">{t('hero.terminal.text')}</p>
            </div>
          </div>
        ) : null}

        <div className="row g-4">
          <div className="col-12 col-lg-8">
            {/* ============ SUMMARY ============ */}
            <div className="admin-report-summary">
              <div>
                <p className="admin-report-summary__title">
                  {t('summary.title')} <span className="admin-report-summary__id">#{report.id}</span>
                </p>
                <p className="admin-report-summary__product">
                  {t('summary.product')}:{' '}
                  {productCardData ? (
                    <Link to={`/products/${report.productId}`}>{productCardData.title}</Link>
                  ) : (
                    t('product.empty')
                  )}{' '}
                  <span className="text-muted">(#{report.productId})</span>
                </p>
              </div>
              <div className="admin-report-summary__status">
                <span className={`admin-report-badge admin-report-badge--lg ${STATUS_BADGE_CLASS[report.status]}`}>
                  {t(`status.${report.status}`)}
                </span>
              </div>

              <dl className="admin-report-summary__meta">
                {report.reporterId != null ? (
                  <div>
                    <dt>{t('summary.reporter')}</dt>
                    <dd>#{report.reporterId}</dd>
                  </div>
                ) : null}
                <div>
                  <dt>{t('summary.created')}</dt>
                  <dd className="is-muted">{formatDateTime(report.createdAt)}</dd>
                </div>
                {report.resolvedAt ? (
                  <div>
                    <dt>{t('summary.resolved')}</dt>
                    <dd className="is-muted">{formatDateTime(report.resolvedAt)}</dd>
                  </div>
                ) : null}
                {report.resolvedByUserId != null ? (
                  <div>
                    <dt>{t('summary.resolvedBy')}</dt>
                    <dd>#{report.resolvedByUserId}</dd>
                  </div>
                ) : null}
                {report.resolution ? (
                  <div>
                    <dt>{t('summary.resolution')}</dt>
                    <dd>{t(`resolution.${report.resolution}`)}</dd>
                  </div>
                ) : null}
              </dl>
            </div>

            {/* ============ CONTEXT ============ */}
            <div className="admin-report-section">
              <h2 className="admin-report-section__title">
                <i className="bi bi-info-circle" aria-hidden="true" />
                {t('context.title')}
              </h2>

              <div className="mb-3">
                <p className="admin-report-summary__title mb-1">{t('context.reason')}</p>
                <p className="mb-0">
                  <span className={`reason-chip ${REASON_MODIFIER[report.reason]}`}>
                    <span className="reason-chip__dot" aria-hidden="true" />
                    {t(`reason.${report.reason}`)}
                  </span>
                </p>
              </div>

              <div>
                <p className="admin-report-summary__title mb-1">{t('context.comments')}</p>
                {report.comments ? (
                  <ExpandableText
                    text={report.comments}
                    id="report-comments"
                    lines="5"
                    moreLabel={t('expandableText.more')}
                    lessLabel={t('expandableText.less')}
                  />
                ) : (
                  <p className="admin-report-section__body admin-report-section__body--muted mb-0">
                    {t('context.commentsEmpty')}
                  </p>
                )}
              </div>
            </div>

            {/* ============ CONVERSATION ============ */}
            {showConversation ? (
              <div className="admin-report-section">
                <h2 className="admin-report-section__title">
                  <i className="bi bi-chat-left-text" aria-hidden="true" />
                  {t('conversation.title')}
                </h2>
                <div className="conversation">
                  {adminMessage ? (
                    <div className="conversation-bubble conversation-bubble--admin">
                      <span className="conversation-bubble__avatar" aria-hidden="true">
                        A
                      </span>
                      <div className="conversation-bubble__body">
                        <div className="conversation-bubble__head">
                          <span className="conversation-bubble__author">{t('conversation.roleAdmin')}</span>
                          <span className="conversation-bubble__timestamp">
                            {formatDateTime(adminMessage.createdAt)}
                          </span>
                        </div>
                        <ExpandableText
                          text={adminMessage.text}
                          id="report-admin-question"
                          lines="5"
                          moreLabel={t('expandableText.more')}
                          lessLabel={t('expandableText.less')}
                        />
                      </div>
                    </div>
                  ) : null}

                  {providerMessage ? (
                    <div className="conversation-bubble conversation-bubble--provider">
                      <span className="conversation-bubble__avatar" aria-hidden="true">
                        P
                      </span>
                      <div className="conversation-bubble__body">
                        <div className="conversation-bubble__head">
                          <span className="conversation-bubble__author">{t('conversation.roleProvider')}</span>
                          <span className="conversation-bubble__timestamp">
                            {formatDateTime(providerMessage.createdAt)}
                          </span>
                        </div>
                        <ExpandableText
                          text={providerMessage.text}
                          id="report-provider-response"
                          lines="5"
                          moreLabel={t('expandableText.more')}
                          lessLabel={t('expandableText.less')}
                        />
                      </div>
                    </div>
                  ) : (
                    <div className="admin-callout">
                      <span className="admin-callout__icon" aria-hidden="true">
                        <i className="bi bi-hourglass-split" />
                      </span>
                      <div className="admin-callout__body">
                        <p className="admin-callout__text">{t('conversation.awaitingResponse')}</p>
                      </div>
                    </div>
                  )}
                </div>
              </div>
            ) : null}

            {/* ============ ASK PROVIDER ============ */}
            {showAskProvider ? (
              <div className="admin-report-section">
                <h2 className="admin-report-section__title">
                  <i className="bi bi-question-circle" aria-hidden="true" />
                  {t('askProvider.title')}
                </h2>
                <p className="text-muted small mb-3">{t('askProvider.subtitle')}</p>

                {conflict ? (
                  <div className="admin-callout admin-callout--warning mb-3">
                    <span className="admin-callout__icon" aria-hidden="true">
                      <i className="bi bi-shield-slash" />
                    </span>
                    <div className="admin-callout__body">
                      <p className="admin-callout__title">{t('conflict.title')}</p>
                      <p className="admin-callout__text">{t('conflict.text')}</p>
                    </div>
                  </div>
                ) : null}

                <div className="admin-callout admin-callout--warning mb-3">
                  <span className="admin-callout__icon" aria-hidden="true">
                    <i className="bi bi-exclamation-triangle" />
                  </span>
                  <div className="admin-callout__body">
                    <p className="admin-callout__title">{t('askProvider.privacyTitle')}</p>
                    <p className="admin-callout__text">{t('askProvider.privacyText')}</p>
                  </div>
                </div>

                <TextInput
                  id="askQuestion"
                  label={t('askProvider.questionLabel')}
                  placeholder={t('askProvider.placeholder')}
                  textarea
                  rows={4}
                  maxLength={2000}
                  className="mb-3"
                  disabled={conflict}
                  value={askQuestion}
                  onChange={(event) => setAskQuestion(event.target.value)}
                  error={askError}
                />
                <div className="d-flex justify-content-end">
                  <Button
                    text={t('askProvider.submit')}
                    variant="primary"
                    size="md"
                    disabled={conflict || askMutation.isPending}
                    onClick={handleAskClick}
                  />
                </div>
              </div>
            ) : null}

            {/* ============ RESOLVE ============ */}
            {showResolve ? (
              <div id="resolve-section" className="admin-report-section admin-report-section--resolve">
                <h2 className="admin-report-section__title">
                  <i className="bi bi-shield-check" aria-hidden="true" />
                  {t('resolve.title')}
                </h2>
                <p className="text-muted small mb-3">{t('resolve.subtitle')}</p>

                {conflict ? (
                  <div className="admin-callout admin-callout--warning mb-3">
                    <span className="admin-callout__icon" aria-hidden="true">
                      <i className="bi bi-shield-slash" />
                    </span>
                    <div className="admin-callout__body">
                      <p className="admin-callout__title">{t('conflict.title')}</p>
                      <p className="admin-callout__text">{t('conflict.text')}</p>
                    </div>
                  </div>
                ) : null}

                {report.hasAdminQuestion && !report.hasProviderResponse ? (
                  <div className="admin-callout admin-callout--warning mb-3">
                    <span className="admin-callout__icon" aria-hidden="true">
                      <i className="bi bi-hourglass-split" />
                    </span>
                    <div className="admin-callout__body">
                      <p className="admin-callout__title">{t('resolve.waitingTitle')}</p>
                      <p className="admin-callout__text">{t('resolve.waitingText')}</p>
                    </div>
                  </div>
                ) : null}

                {resolveErrors.general ? (
                  <p className="publish-field__error">{resolveErrors.general}</p>
                ) : null}

                <form onSubmit={handleResolveSubmit}>
                  <Select
                    id="resolutionField"
                    label={t('resolve.resolutionLabel')}
                    placeholder={t('resolve.resolutionPlaceholder')}
                    options={ADMIN_SELECTABLE_RESOLUTIONS.map((value) => ({
                      value,
                      label: t(`resolution.action.${value}`),
                    }))}
                    className="mb-3"
                    disabled={conflict}
                    value={resolution}
                    onChange={(event) => setResolution(event.target.value as ReportResolution)}
                    error={resolveErrors.resolution}
                  />
                  <TextInput
                    id="adminReason"
                    label={t('resolve.reasonLabel')}
                    placeholder={t('resolve.reasonPlaceholder')}
                    textarea
                    rows={3}
                    maxLength={500}
                    className="mb-3"
                    disabled={conflict}
                    value={resolveReason}
                    onChange={(event) => setResolveReason(event.target.value)}
                    error={resolveErrors.reason}
                  />
                  <div className="d-flex gap-2 justify-content-end">
                    <Button text={t('resolve.cancel')} variant="secondary" size="md" to="/admin/reports" />
                    <Button
                      text={t('resolve.submit')}
                      variant="primary"
                      size="md"
                      type="submit"
                      disabled={conflict || !resolution || resolveMutation.isPending}
                    />
                  </div>
                </form>
              </div>
            ) : null}
          </div>

          {/* ============ SIDEBAR ============ */}
          <aside className="col-12 col-lg-4">
            <div className="admin-report-section">
              <h2 className="admin-report-section__title">
                <i className="bi bi-clock-history" aria-hidden="true" />
                {t('history.title')}
              </h2>

              <div className="admin-timeline-wrapper">
                <ul className="admin-timeline">
                  {(timeline ?? []).map((action) => (
                    <li key={action.id} className={`admin-timeline__item ${timelineItemClass(action.actionType) ?? ''}`}>
                      <span className="admin-timeline__dot" aria-hidden="true" />
                      <span className="admin-timeline__action">{t(`actionType.${action.actionType}`)}</span>
                      <span className="admin-timeline__meta">
                        {t('history.actor', { id: action.adminUserId })} · {formatDateTime(action.createdAt)}
                      </span>
                    </li>
                  ))}
                  <li className="admin-timeline__item">
                    <span className="admin-timeline__dot" aria-hidden="true" />
                    <span className="admin-timeline__action">{t('history.reportCreated')}</span>
                    <span className="admin-timeline__meta">{formatDateTime(report.createdAt)}</span>
                  </li>
                </ul>
              </div>
            </div>

            <div className="admin-report-section admin-report-section--product">
              <h2 className="admin-report-section__title">
                <i className="bi bi-box-seam" aria-hidden="true" />
                {t('product.title')}
              </h2>
              <p className="text-muted small mb-3">{t('product.subtitle')}</p>

              {productCardData ? (
                <div className="admin-report-product-card">
                  <ProductCard
                    product={productCardData}
                    to={`/products/${report.productId}`}
                    noFavorite
                    prevText={tProductCard('prev')}
                    nextText={tProductCard('next')}
                    reviewsNoneText={tProductCard('reviews.none')}
                    imageAltText={(title) => tProductCard('imageAlt', { title })}
                    ratingAriaText={(score) => tProductCard('rating.aria', { score })}
                    reviewsCountText={(count) => tProductCard('reviews.count', { count })}
                  />
                </div>
              ) : (
                <p className="admin-report-section__body admin-report-section__body--muted mb-0">
                  {t('product.empty')}
                </p>
              )}
            </div>
          </aside>
        </div>
      </div>

      <ConfirmModal
        open={confirmAskOpen}
        onClose={() => setConfirmAskOpen(false)}
        onConfirm={submitAskQuestion}
        title={t('askProvider.confirm.title')}
        body={t('askProvider.confirm.body')}
        confirmText={t('askProvider.confirm.confirmBtn')}
        cancelText={t('askProvider.confirm.cancelBtn')}
        iconClass="bi bi-question-circle"
      />
    </section>
  );
}
