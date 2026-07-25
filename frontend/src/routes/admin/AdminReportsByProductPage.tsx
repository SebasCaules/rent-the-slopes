// AdminReportsByProductPage — S-F3.4, `/admin/reports/by-product/:productId`
// (`04 V5 §5`, `05 §S-F3.4`).
//
// Guard: ADMIN (route-level `ProtectedRoute role="ADMIN"`, UX-only — `04 §1.6`). Additional
// conflict-of-interest gate (D-21): every report on this product carries the same
// `conflictOfInterest` (the logged admin is the product's own provider) — when true, EVERY
// field of the bulk-resolve form is disabled + a warning banner shows, mirroring the JSP's
// `<sec:authorize access="@productAccessHandler.isOwner(...)">` check. The backend
// `@PreAuthorize` on the real bulk-resolve endpoint stays the authority (403 either way).
//
// Estado-en-URL: `page` only (paginates the report list; no filters on this screen).
//
// Product 404 = whole-page 404 (mirrors the JSP: `productService.getProductById(productId)`
// throws `ResourceNotFoundException` and the ENTIRE view 404s — same pattern already used by
// `ProductDetailPage`/`AdminReportDetailPage` for their own product/report guards).
//
// Bulk resolve — real scope change vs the legacy server (see `api/queries/adminReportsByProduct.ts`
// file header for the full rationale): N × `PATCH /reports/{id}`, one per PENDING report on the
// CURRENT page only, tolerating partial failure. The summary counts (pending/resolved/rejected)
// come from the decorated `X-Rent-Slopes-Report-*` headers (aggregated server-side across every
// page) — the reason-distribution chips the legacy JSP showed (`summary.reasons`/`countByReason`)
// have no defined transport in the decorated-header contract (see the query file's note) and are
// deliberately omitted here rather than recomputed over the partial page.
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { AdminTabs } from '../../components/AdminTabs';
import { AdminReportItem } from '../../components/AdminReportItem';
import type { ReportData } from '../../components/AdminReportItem';
import { ProductCard } from '../../components/ProductCard';
import { Select } from '../../components/Select';
import { TextInput } from '../../components/TextInput';
import { Button } from '../../components/Button';
import { Pagination } from '../../components/Pagination';
import { ErrorPage } from '../../components/ErrorPage';
import { errorPageProps } from '../../api/client';
import { useToast } from '../../components/ToastProvider';
import { useProductDetail } from '../../api/queries/productDetail';
import {
  ADMIN_SELECTABLE_RESOLUTIONS,
  useAdminProductReports,
  useBulkResolveReports,
  useReporterSummaries,
  useUserSummary,
} from '../../api/queries/adminReportsByProduct';
import type { ReportDto, ReportResolutionName } from '../../api/queries/adminReportsByProduct';
import { CURRENCY_SLUG } from '../../lib/domain';
import type { Currency } from '../../lib/domain';
import { useDocumentTitle } from '../useDocumentTitle';

/** `dd/MM/yyyy HH:mm`, same fixed (non-locale-aware) pattern as `pawfn:fmtDateTime`
 * (`docs/views-and-jsp.md`) — same helper shape as `AdminReportDetailPage`/`AdminReportsRepeatedPage`. */
function formatDateTime(iso: string): string {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(date.getDate())}/${pad(date.getMonth() + 1)}/${date.getFullYear()} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

/** `dd/MM/yyyy`, same fixed pattern as `pawfn:fmtDate` (date-only — first/last reported dates). */
function formatDate(iso: string): string {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(date.getDate())}/${pad(date.getMonth() + 1)}/${date.getFullYear()}`;
}

function imageUrl(imageId: number | undefined | null): string | undefined {
  return imageId != null ? `/api/images/${imageId}` : undefined;
}

export function AdminReportsByProductPage() {
  useDocumentTitle('adminReportsByProduct.title');
  const { t } = useTranslation('adminReportsByProduct');
  const { t: tCommon } = useTranslation('common');
  const { t: tProductCard } = useTranslation('productCard');
  const { show: showToast } = useToast();

  const params = useParams<{ productId: string }>();
  const productId = params.productId ? Number(params.productId) : NaN;
  const validProductId = Number.isFinite(productId) ? productId : null;

  const [searchParams, setSearchParams] = useSearchParams();
  const page = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);

  const [resolution, setResolution] = useState<'' | ReportResolutionName>('');
  const [reason, setReason] = useState('');
  const [confirmed, setConfirmed] = useState(false);

  const { data: product, isLoading: productLoading, isError: productIsError, error: productError } =
    useProductDetail(validProductId);
  const {
    data: reportsData,
    isLoading: reportsLoading,
  } = useAdminProductReports(validProductId, page);
  const reporterById = useReporterSummaries(reportsData?.content ?? []);
  const { data: providerSummary } = useUserSummary(product?.providerId ?? null);
  const bulkResolve = useBulkResolveReports(validProductId);

  if (!validProductId) {
    return <ErrorPage code={404} />;
  }

  if (productLoading) {
    return (
      <section className="section-secondary">
        <div className="container">
          <p>{t('loading')}</p>
        </div>
      </section>
    );
  }

  if (productIsError || !product) {
    const props = errorPageProps(productError) ?? { code: 500 as const };
    return <ErrorPage {...props} />;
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

  const reports = reportsData?.content ?? [];
  const summary = reportsData?.summary;
  const conflictOfInterest = reports.some((report) => report.conflictOfInterest);
  const pendingOnPage = reports.filter((report) => report.status === 'PENDING');

  function toReportData(report: ReportDto): ReportData {
    const reporter = report.reporterId != null ? reporterById.get(report.reporterId) : undefined;
    return {
      id: report.id,
      statusName: report.status,
      statusLabel: t(`status.${report.status}`),
      dateText: formatDateTime(report.createdAt),
      reporterEmail: reporter?.email,
      reporterAvatarUrl: reporter?._links.profilePicture?.href,
      reasonName: report.reason,
      reasonLabel: t(`reason.${report.reason}`),
      comment: report.comments ?? undefined,
    };
  }

  async function handleBulkSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (!resolution || !confirmed || pendingOnPage.length === 0 || bulkResolve.isPending) {
      return;
    }
    const reportIds = pendingOnPage.map((report) => report.id);
    const resolutionLabel = t(`resolution.${resolution}`);
    const result = await bulkResolve.mutateAsync({ reportIds, resolution, reason: reason.trim() || undefined });
    setResolution('');
    setReason('');
    setConfirmed(false);
    if (result.failedCount === 0) {
      showToast(t('flash.bulkResolved', { count: result.succeededCount, resolution: resolutionLabel }), 'success');
    } else if (result.succeededCount > 0) {
      showToast(
        t('flash.bulkPartial', {
          succeeded: result.succeededCount,
          total: reportIds.length,
          failed: result.failedCount,
          resolution: resolutionLabel,
        }),
        'warning',
      );
    } else {
      showToast(t('flash.bulkFailed'), 'error');
    }
  }

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader
          title={t('title', { id: product.id })}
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

        <div className="row g-4">
          <div className="col-12 col-lg-8">
            {/* ============ Report context: title + provider + first/last + counts ============ */}
            <div className="admin-report-section">
              <span className="product-report-header__eyebrow">{t('eyebrow', { id: product.id })}</span>
              <h2 className="product-report-header__title">
                <Link to={`/products/${product.id}`}>{product.title}</Link>
              </h2>

              <div className="product-report-header__meta">
                {providerSummary ? (
                  <span>
                    <strong>{t('provider')}:</strong> {providerSummary.email}
                  </span>
                ) : null}
                {summary?.firstReportedAt ? (
                  <span>
                    <strong>{t('firstReportedAt')}:</strong> {formatDate(summary.firstReportedAt)}
                  </span>
                ) : null}
                {summary?.lastReportedAt ? (
                  <span>
                    <strong>{t('lastReportedAt')}:</strong> {formatDate(summary.lastReportedAt)}
                  </span>
                ) : null}
              </div>

              <div className="stat-cluster">
                <span className="stat-pill stat-pill--pending">
                  <span className="stat-pill__num">{summary?.pending ?? 0}</span>
                  <span className="stat-pill__label">{t('summary.pending')}</span>
                </span>
                <span className="stat-pill stat-pill--resolved">
                  <span className="stat-pill__num">{summary?.resolved ?? 0}</span>
                  <span className="stat-pill__label">{t('summary.resolved')}</span>
                </span>
                <span className="stat-pill">
                  <span className="stat-pill__num">{summary?.rejected ?? 0}</span>
                  <span className="stat-pill__label">{t('summary.rejected')}</span>
                </span>
              </div>
            </div>

            {/* ============ Bulk resolve panel (only while there is something pending on this page) ============ */}
            <div className="admin-report-section">
              <h2 className="admin-report-section__title">
                <i className="bi bi-stack" aria-hidden="true" />
                {t('bulk.title')}
              </h2>
              {summary && summary.pending > 0 ? (
                <>
                  <p className="text-muted small mb-3">{t('bulk.subtitle')}</p>

                  {conflictOfInterest ? (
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

                  <form onSubmit={handleBulkSubmit}>
                    <Select
                      id="bulkResolutionField"
                      label={t('bulk.resolutionLabel')}
                      placeholder={t('bulk.resolutionPlaceholder')}
                      options={ADMIN_SELECTABLE_RESOLUTIONS.map((value) => ({
                        value,
                        label: t(`resolution.action.${value}`),
                      }))}
                      className="mb-3"
                      disabled={conflictOfInterest}
                      value={resolution}
                      onChange={(event) => setResolution(event.target.value as ReportResolutionName)}
                    />
                    <TextInput
                      id="bulkReasonField"
                      label={t('bulk.reasonLabel')}
                      textarea
                      rows={3}
                      maxLength={500}
                      className="mb-3"
                      disabled={conflictOfInterest}
                      value={reason}
                      onChange={(event) => setReason(event.target.value)}
                    />
                    <div className="form-check mb-3">
                      <input
                        type="checkbox"
                        id="bulkConfirmedField"
                        className="form-check-input"
                        checked={confirmed}
                        disabled={conflictOfInterest}
                        onChange={(event) => setConfirmed(event.target.checked)}
                      />
                      <label htmlFor="bulkConfirmedField" className="form-check-label">
                        {t('bulk.confirmation')}
                      </label>
                    </div>
                    <div className="d-flex justify-content-end">
                      <Button
                        text={bulkResolve.isPending ? t('bulk.submitting') : t('bulk.submit')}
                        variant="primary"
                        size="md"
                        type="submit"
                        disabled={
                          conflictOfInterest || !resolution || !confirmed || pendingOnPage.length === 0 || bulkResolve.isPending
                        }
                      />
                    </div>
                  </form>
                </>
              ) : (
                <div className="admin-callout admin-callout--success">
                  <span className="admin-callout__icon" aria-hidden="true">
                    <i className="bi bi-check-circle" />
                  </span>
                  <div className="admin-callout__body">
                    <p className="admin-callout__text mb-0">{t('empty.allResolved')}</p>
                  </div>
                </div>
              )}
            </div>

            {/* ============ Report list ============ */}
            <div className="admin-report-section">
              <h2 className="admin-report-section__title">
                <i className="bi bi-list-ul" aria-hidden="true" />
                {t('list.title')}
              </h2>
              {!reportsLoading && reports.length === 0 ? (
                <p className="admin-report-section__body admin-report-section__body--muted mb-0">
                  {t('list.empty')}
                </p>
              ) : (
                <>
                  <ul className="admin-report-item-list">
                    {reports.map((report) => (
                      <AdminReportItem
                        key={report.id}
                        report={toReportData(report)}
                        showProduct={false}
                        detailTo={`/admin/reports/${report.id}`}
                        productLabel={t('item.product')}
                        reporterLabel={t('item.reporter')}
                        reasonRowLabel={t('item.reason')}
                        commentsLabel={t('item.comments')}
                        viewDetailLabel={t('item.viewDetail')}
                      />
                    ))}
                  </ul>

                  {reportsData ? (
                    <Pagination
                      links={reportsData.links}
                      totalCount={reportsData.totalCount}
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
          </div>

          {/* ============ Reported product (aside) ============ */}
          <aside className="col-12 col-lg-4">
            <div className="product-reports-aside">
              <ProductCard
                product={{
                  title: product.title,
                  imageUrls: product.imageIds.map((id) => imageUrl(id) ?? ''),
                  location: product.location,
                  rating: product.averageRating,
                  ratingCount: product.ratingCount,
                }}
                price={{
                  amount: product.effectivePrice.amount,
                  currencySymbol: t(
                    `currencySymbol.${CURRENCY_SLUG[product.effectivePrice.currency as Currency] ?? product.effectivePrice.currency.toLowerCase()}`,
                  ),
                }}
                to={`/products/${product.id}`}
                noFavorite
                prevText={tProductCard('prev')}
                nextText={tProductCard('next')}
                reviewsNoneText={tProductCard('reviews.none')}
                imageAltText={(title) => tProductCard('imageAlt', { title })}
                ratingAriaText={(score) => tProductCard('rating.aria', { score })}
                reviewsCountText={(count) => tProductCard('reviews.count', { count })}
              />
            </div>
          </aside>
        </div>
      </div>
    </section>
  );
}
