// AdminReportsPage — S-F3.2, `/admin/reports` (`04 V5 §3`, `05 §S-F3.2`).
//
// Guard: ADMIN (autoridad real = backend `/admin/**` -> hasRole("ADMIN")`; el
// `ProtectedRoute role="ADMIN"` de esta ruta es solo UX, `04 §1.6`).
//
// Filtros: 6 claves staged vía `useDeferredFilters` (S-F3.0) — `status`/`reason`/`product`/
// `reporter`/`from`/`to` — mismo patrón "chips + Aplicar" que `assets/js/admin-filters.js`: editar
// un `<select>`/input o quitar un chip solo STAGEA el cambio (`draft`), nunca dispara la query; el
// cambio se compromete (`applied`, lo que la query usa) recién al tocar "Aplicar", que además
// resetea `page` a 1 (mismo `<input type="hidden" name="page" value="1">` del form legacy).
// `from`/`to` son dos claves separadas en el hook pero UN solo filtro lógico de fecha — se tratan
// como una unidad para el contador de filtros activos y el chip (4 variantes: exacta/rango/
// solo-desde/solo-hasta, igual que `admin/reports.jsp`).
//
// Datos: `ReportDto` no viaja denormalizado (`00 R15`) — el producto y el reportante de cada fila
// se resuelven en PARALELO vía `useReportRowDetails` (`useQueries`, nunca un loop secuencial ni
// requests por fila anidados).
//
// Fuera de alcance de esta pantalla (04 V5 §3 / 05 §S-F3.2): no hay acción de resolución rápida
// acá — la JSP original (`admin/reports.jsp`) solo linkea a "Ver detalle"; resolver un reporte
// (`PATCH /reports/{id} {resolution}`) vive en la pantalla de detalle / "por producto"
// (S-F3.4/S-F3.6), que sí exponen el flujo `AdminSelectableResolution`.
import { useTranslation } from 'react-i18next';
import { Link, useSearchParams } from 'react-router-dom';
import { PageHeader } from '../../components/PageHeader';
import { AdminTabs } from '../../components/AdminTabs';
import { ReportsSubTabs } from '../../components/ReportsSubTabs';
import { Select } from '../../components/Select';
import { TextInput } from '../../components/TextInput';
import { DateRangePicker } from '../../components/DateRangePicker';
import type { DateRangeValue } from '../../components/DateRangePicker';
import { Button } from '../../components/Button';
import { EmptyState } from '../../components/EmptyState';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { Pagination } from '../../components/Pagination';
import { cx } from '../../lib/cx';
import { errorPageProps } from '../../api/client';
import { REPORT_REASONS } from '../../lib/domain';
import { useDeferredFilters } from '../../hooks/useDeferredFilters';
import { useAdminReportsList, useReportRowDetails } from '../../api/queries/adminReports';
import type { AdminReportStatus } from '../../api/queries/adminReports';
import { useDocumentTitle } from '../useDocumentTitle';

const FILTER_KEYS = ['status', 'reason', 'product', 'reporter', 'from', 'to'] as const;

const REPORT_STATUSES: AdminReportStatus[] = ['PENDING', 'RESOLVED', 'REJECTED'];

const STATUS_BADGE_CLASS: Record<AdminReportStatus, string> = {
  PENDING: 'admin-report-badge--pending',
  RESOLVED: 'admin-report-badge--resolved',
  REJECTED: 'admin-report-badge--rejected',
};

const PLACEHOLDER_IMAGE = `${import.meta.env.BASE_URL}assets/images/product-placeholder.jpg`;

/** `YYYY-MM-DD` -> `dd/MM/yyyy` (pawfn:fmtDate equivalent; string-split, no `Date`/TZ involved). */
function formatIsoDate(iso: string): string {
  const [year, month, day] = iso.split('-');
  return `${day}/${month}/${year}`;
}

/** ISO datetime (`YYYY-MM-DDTHH:mm:ss`) -> `dd/MM/yyyy HH:mm` (pawfn:fmtDateTime equivalent). */
function formatDateTime(iso: string): string {
  const [datePart, timePart] = iso.split('T');
  const [hour, minute] = (timePart ?? '00:00').split(':');
  return `${formatIsoDate(datePart)} ${hour}:${minute}`;
}

export function AdminReportsPage() {
  useDocumentTitle('adminReports.title');
  const { t } = useTranslation('adminReports');
  const { t: tCommon } = useTranslation('common');

  const [searchParams, setSearchParams] = useSearchParams();
  const page = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);

  const filters = useDeferredFilters(FILTER_KEYS, 'page');
  const { applied, draft, dirty, setDraft, removeDraft, apply, clear } = filters;

  const { data, isLoading, isError, error } = useAdminReportsList(applied, page);
  const content = data?.content ?? [];
  const { productById, reporterById } = useReportRowDetails(content);

  if (isError) {
    return <ErrorPage {...(errorPageProps(error) ?? { code: 500 })} />;
  }

  const hasDateFilter = applied.from !== '' || applied.to !== '';
  const nonDateActiveCount = filters.activeKeys.filter((key) => key !== 'from' && key !== 'to').length;
  const activeFilterCount = nonDateActiveCount + (hasDateFilter ? 1 : 0);
  const hasFilters = activeFilterCount > 0;

  const isEmpty = !isLoading && content.length === 0;

  function handleNavigatePage(url: string): void {
    const target = new URL(url, window.location.origin);
    const targetPage = target.searchParams.get('page');
    const next = new URLSearchParams(searchParams);
    if (targetPage) {
      next.set('page', targetPage);
    }
    setSearchParams(next);
  }

  const statusOptions = REPORT_STATUSES.map((status) => ({ value: status, label: t(`status.${status}`) }));
  const reasonOptions = REPORT_REASONS.map((reason) => ({ value: reason, label: t(`reason.${reason}`) }));

  const dateChipText = (() => {
    if (!hasDateFilter) {
      return '';
    }
    if (applied.from && applied.to && applied.from === applied.to) {
      return t('filters.chip.exactDate', { value: formatIsoDate(applied.from) });
    }
    if (applied.from && applied.to) {
      return t('filters.chip.rangeDate', { from: formatIsoDate(applied.from), to: formatIsoDate(applied.to) });
    }
    if (applied.from) {
      return t('filters.chip.fromDate', { value: formatIsoDate(applied.from) });
    }
    return t('filters.chip.toDate', { value: formatIsoDate(applied.to) });
  })();

  const dateRangeValue: DateRangeValue = { start: draft.from || undefined, end: draft.to || undefined };

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} className="admin-header" />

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

        <ReportsSubTabs
          active="dashboard"
          ariaLabel={t('subTabs.aria')}
          labels={{ dashboard: t('subTabs.dashboard'), repeated: t('subTabs.repeated') }}
          className="mb-3"
        />

        <section className="admin-panel" aria-labelledby="adminReportsFiltersTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-funnel" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminReportsFiltersTitle" className="admin-panel__title">
                  {t('filters.panelTitle')}
                </h2>
                <p className="admin-panel__subtitle">{t('filters.panelSubtitle')}</p>
              </div>
            </div>
            {hasFilters ? (
              <span className="admin-panel__count admin-panel__count--accent" aria-label={t('panelCountAria')}>
                {activeFilterCount}
              </span>
            ) : null}
          </header>
          <div className="admin-panel__body admin-panel__body--padded">
            <form
              className="admin-filters"
              onSubmit={(event) => {
                event.preventDefault();
                apply();
              }}
            >
              <div className="row g-3 align-items-end">
                <div className="col-md-3">
                  <Select
                    id="filterStatus"
                    label={t('filters.status')}
                    options={statusOptions}
                    placeholder={t('filters.all')}
                    value={draft.status}
                    onChange={(event) => setDraft('status', event.target.value)}
                  />
                </div>
                <div className="col-md-3">
                  <Select
                    id="filterReason"
                    label={t('filters.reason')}
                    options={reasonOptions}
                    placeholder={t('filters.all')}
                    value={draft.reason}
                    onChange={(event) => setDraft('reason', event.target.value)}
                  />
                </div>
                <div className="col-md-3 admin-filters__date-range">
                  <DateRangePicker
                    id="filterReportsDateRange"
                    label={t('filters.dateRange')}
                    labelClass="small fw-semibold"
                    placeholder={t('filters.dateRangePlaceholder')}
                    value={dateRangeValue}
                    onChange={(range) => {
                      setDraft('from', range.start ?? '');
                      setDraft('to', range.end ?? '');
                    }}
                    allowPast
                    allowFuture={false}
                    allowSameDay
                    filterModes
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
                      filterGroupAria: t('calendar.filterGroupAria'),
                      filterModeExact: t('calendar.filterModeExact'),
                      filterModeFrom: t('calendar.filterModeFrom'),
                      filterModeUntil: t('calendar.filterModeUntil'),
                      filterModeRange: t('calendar.filterModeRange'),
                      filterSummaryExact: t('calendar.filterSummaryExact'),
                      filterSummaryFrom: t('calendar.filterSummaryFrom'),
                      filterSummaryUntil: t('calendar.filterSummaryUntil'),
                      filterSummaryRange: t('calendar.filterSummaryRange'),
                      filterEmptyExact: t('calendar.filterEmptyExact'),
                      filterEmptyFrom: t('calendar.filterEmptyFrom'),
                      filterEmptyUntil: t('calendar.filterEmptyUntil'),
                      filterEmptyRange: t('calendar.filterEmptyRange'),
                      filterDisplayFrom: t('calendar.filterDisplayFrom'),
                      filterDisplayUntil: t('calendar.filterDisplayUntil'),
                    }}
                  />
                </div>
                <div className="col-auto ms-auto">
                  <span className="form-label small fw-semibold admin-filters__label-spacer" aria-hidden="true">
                    &nbsp;
                  </span>
                  <div className="admin-filters__actions">
                    <Button text={t('filters.apply')} variant="primary" size="sm" type="submit" iconClass="bi-funnel-fill" />
                    <Button text={t('filters.clear')} variant="secondary" size="sm" type="button" onClick={clear} />
                  </div>
                </div>
              </div>

              <div className="row g-3 mt-1">
                <div className="col-md-6">
                  <TextInput
                    id="filterProductQuery"
                    label={t('filters.productQuery')}
                    placeholder={t('filters.productQueryPlaceholder')}
                    value={draft.product}
                    onChange={(event) => setDraft('product', event.target.value)}
                  />
                </div>
                <div className="col-md-6">
                  <TextInput
                    id="filterReporterQuery"
                    label={t('filters.reporterQuery')}
                    placeholder={t('filters.reporterQueryPlaceholder')}
                    value={draft.reporter}
                    onChange={(event) => setDraft('reporter', event.target.value)}
                  />
                </div>
              </div>

              {hasFilters ? (
                <div className="admin-filter-summary">
                  <span className="admin-filter-summary__label">
                    {activeFilterCount === 1 ? t('filters.activeOne') : t('filters.activeMany', { count: activeFilterCount })}
                  </span>
                  {applied.status ? (
                    <span className="admin-filter-chip">
                      <i className="bi bi-shield-check" aria-hidden="true" />
                      {t('filters.chip.status', { value: t(`status.${applied.status}`) })}
                      <button
                        type="button"
                        className="admin-filter-chip__remove"
                        aria-label={t('filters.chip.remove', { value: t('filters.chip.status', { value: t(`status.${applied.status}`) }) })}
                        onClick={() => removeDraft('status')}
                      >
                        <i className="bi bi-x" aria-hidden="true" />
                      </button>
                    </span>
                  ) : null}
                  {applied.reason ? (
                    <span className="admin-filter-chip">
                      <i className="bi bi-flag" aria-hidden="true" />
                      {t('filters.chip.reason', { value: t(`reason.${applied.reason}`) })}
                      <button
                        type="button"
                        className="admin-filter-chip__remove"
                        aria-label={t('filters.chip.remove', { value: t('filters.chip.reason', { value: t(`reason.${applied.reason}`) }) })}
                        onClick={() => removeDraft('reason')}
                      >
                        <i className="bi bi-x" aria-hidden="true" />
                      </button>
                    </span>
                  ) : null}
                  {hasDateFilter ? (
                    <span className="admin-filter-chip">
                      <i className="bi bi-calendar-event" aria-hidden="true" />
                      {dateChipText}
                      <button
                        type="button"
                        className="admin-filter-chip__remove"
                        aria-label={t('filters.chip.remove', { value: dateChipText })}
                        onClick={() => {
                          removeDraft('from');
                          removeDraft('to');
                        }}
                      >
                        <i className="bi bi-x" aria-hidden="true" />
                      </button>
                    </span>
                  ) : null}
                  {applied.product ? (
                    <span className="admin-filter-chip">
                      <i className="bi bi-box-seam" aria-hidden="true" />
                      {t('filters.chip.productQuery', { value: applied.product })}
                      <button
                        type="button"
                        className="admin-filter-chip__remove"
                        aria-label={t('filters.chip.remove', { value: t('filters.chip.productQuery', { value: applied.product }) })}
                        onClick={() => removeDraft('product')}
                      >
                        <i className="bi bi-x" aria-hidden="true" />
                      </button>
                    </span>
                  ) : null}
                  {applied.reporter ? (
                    <span className="admin-filter-chip">
                      <i className="bi bi-person" aria-hidden="true" />
                      {t('filters.chip.reporterQuery', { value: applied.reporter })}
                      <button
                        type="button"
                        className="admin-filter-chip__remove"
                        aria-label={t('filters.chip.remove', { value: t('filters.chip.reporterQuery', { value: applied.reporter }) })}
                        onClick={() => removeDraft('reporter')}
                      >
                        <i className="bi bi-x" aria-hidden="true" />
                      </button>
                    </span>
                  ) : null}
                </div>
              ) : null}

              {dirty ? (
                <p className="admin-filters__pending">
                  <i className="bi bi-arrow-repeat" aria-hidden="true" />
                  {t('filters.pending')}
                </p>
              ) : null}
            </form>
          </div>
        </section>

        <section className="admin-panel" aria-labelledby="adminReportsListTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-flag" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminReportsListTitle" className="admin-panel__title">
                  {t('list.title')}
                </h2>
                <p className="admin-panel__subtitle">{t('list.subtitle')}</p>
              </div>
            </div>
            <span className="admin-panel__count" aria-label={t('panelCountAria')}>
              {data?.totalCount ?? 0}
            </span>
          </header>
          <div className="admin-panel__body">
            {isLoading ? (
              <PageLoading text={t('loading')} />
            ) : isEmpty ? (
              hasFilters ? (
                <EmptyState
                  icon="bi-funnel"
                  title={t('empty.filtered.title')}
                  description={t('empty.filtered.description')}
                  ctaText={t('empty.filtered.cta')}
                  ctaTo="/admin/reports"
                  compact
                />
              ) : (
                <EmptyState icon="bi-shield-check" title={t('empty.title')} description={t('empty.description')} compact />
              )
            ) : (
              <div className="admin-table-wrap">
                <table className="admin-table">
                  <thead>
                    <tr>
                      <th className="admin-table__cell-id">{t('column.id')}</th>
                      <th>{t('column.product')}</th>
                      <th>{t('column.reporter')}</th>
                      <th>{t('column.reason')}</th>
                      <th>{t('column.status')}</th>
                      <th>{t('column.created')}</th>
                      <th className="admin-table__cell-actions">{t('column.actions')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {content.map((report) => {
                      const product = productById.get(report.productId);
                      const reporter = report.reporterId != null ? reporterById.get(report.reporterId) : undefined;
                      const coverImageUrl =
                        product && product.imageIds.length > 0 ? `/api/images/${product.imageIds[0]}` : undefined;
                      const reporterAvatarUrl = reporter?._links.profilePicture?.href;

                      return (
                        <tr key={report.id}>
                          <td className="admin-table__cell-id">#{report.id}</td>
                          <td>
                            <div className="admin-table__cell-product">
                              {coverImageUrl ? (
                                <img className="admin-table__cell-thumb" src={coverImageUrl} alt={product?.title ?? ''} />
                              ) : (
                                <img
                                  className="admin-table__cell-thumb admin-table__cell-thumb--placeholder"
                                  src={PLACEHOLDER_IMAGE}
                                  alt=""
                                />
                              )}
                              <Link to={`/products/${report.productId}`} className="admin-table__cell-product-link">
                                {product?.title ?? ''}
                              </Link>
                            </div>
                          </td>
                          <td className="admin-table__cell-reporter">
                            <div className="admin-table__cell-reporter-row">
                              {reporterAvatarUrl ? (
                                <img className="admin-table__cell-avatar" src={reporterAvatarUrl} alt="" />
                              ) : (
                                <span className="admin-table__cell-avatar admin-table__cell-avatar--placeholder" aria-hidden="true">
                                  <i className="bi bi-person-fill" />
                                </span>
                              )}
                              <span>{reporter?.email ?? ''}</span>
                            </div>
                          </td>
                          <td className="admin-table__cell-reason">{t(`reason.${report.reason}`)}</td>
                          <td>
                            <span className={cx('admin-report-badge', STATUS_BADGE_CLASS[report.status])}>
                              {t(`status.${report.status}`)}
                            </span>
                          </td>
                          <td className="admin-table__cell-when">{formatDateTime(report.createdAt)}</td>
                          <td className="admin-table__cell-actions">
                            <Button
                              to={`/admin/reports/${report.id}`}
                              text={t('action.view')}
                              variant="outline"
                              size="sm"
                              iconClass="bi-eye-fill"
                            />
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </section>

        {data && !isEmpty ? (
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
      </div>
    </section>
  );
}
