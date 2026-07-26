// AdminActionsPage — S-F3.7, `/admin/actions` (`04 V5 §8`, `05 §S-F3.7`).
//
// Guard: ADMIN (backend `/admin/**` -> hasRole("ADMIN")`; the `ProtectedRoute role="ADMIN"` on
// this route is UX-only, `04 §1.6`). Read-only audit log — no mutations, no `@PreAuthorize`
// resource ownership to reason about.
//
// Estado-en-URL: `page` is read/written directly via `useSearchParams` (same pattern as
// `AdminUsersPage`); `actionType`/`actor`/`from`/`to` are managed by `useDeferredFilters`
// (S-F3.0) — the staged "chips + Aplicar" replacement for the JSP's `admin-filters.js`
// (`window.initAdminFilters`): editing a control or removing a chip only stages the change
// (`draft`) and shows the "cambios sin aplicar" banner; nothing is fetched until "Aplicar" is
// clicked (`apply()`), which also resets `page` to 1 — same semantics as the legacy GET form's
// `<input type="hidden" name="page" value="1">`.
import { useLayoutEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { AdminTabs } from '../../components/AdminTabs';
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
import { useDeferredFilters } from '../../hooks/useDeferredFilters';
import {
  ADMIN_ACTION_TYPES,
  useAdminActionsList,
} from '../../api/queries/adminActions';
import type { AdminActionDto, AdminActionTargetType } from '../../api/queries/adminActions';
import { useDocumentTitle } from '../useDocumentTitle';

const FILTER_KEYS = ['actionType', 'actor', 'from', 'to'] as const;

const TARGET_ICON: Record<AdminActionTargetType, string> = {
  USER: 'bi-person',
  PRODUCT: 'bi-box-seam',
  REPORT: 'bi-flag',
};

const TARGET_CHIP_CLASS: Record<AdminActionTargetType, string> = {
  USER: 'admin-target-chip--user',
  PRODUCT: 'admin-target-chip--product',
  REPORT: 'admin-target-chip--report',
};

const TARGET_LABEL_KEY: Record<AdminActionTargetType, string> = {
  USER: 'target.user',
  PRODUCT: 'target.product',
  REPORT: 'target.report',
};

/** ISO (`yyyy-MM-dd`) -> `dd/MM/yyyy`, same convention as `pawfn:fmtDate` / `CatalogPage.formatDisplayDate`. */
function formatDisplayDate(iso: string): string {
  const [y, m, d] = iso.split('-');
  return `${d}/${m}/${y}`;
}

/** `dd/MM/yyyy HH:mm`, same convention as `pawfn:fmtDateTime`. `createdAt` is a `LocalDateTime`-shaped ISO string (no timezone). */
function formatDisplayDateTime(iso: string): string {
  const [datePart, timePart] = iso.split('T');
  const [h, min] = (timePart ?? '00:00').split(':');
  return `${formatDisplayDate(datePart)} ${h}:${min}`;
}

interface AdminActionReasonProps {
  text: string;
  moreLabel: string;
  lessLabel: string;
}

/**
 * Two-line clamp + "ver más/ver menos" toggle for the free-text `reason` column, ported from
 * `assets/js/expandable-text.js`'s measurement idiom (`scrollHeight - clientHeight > 1`) but
 * using the audit-log-specific `.admin-reason` CSS (2-line clamp, not the 3/5-line
 * `ExpandableText` variants). The toggle only appears when the text actually overflows.
 *
 * Beyond the initial `useLayoutEffect` measurement, a `ResizeObserver` (when available — jsdom
 * doesn't implement it, so this degrades gracefully to mount-time-only measurement in tests)
 * re-measures on any later size change, covering a late web-font swap shifting line-height
 * after mount without a React re-render — the same edge case the JSP's `window.addEventListener('load', init)`
 * re-check guarded against (`05 §S-F3.7`).
 */
function AdminActionReason({ text, moreLabel, lessLabel }: AdminActionReasonProps) {
  const textRef = useRef<HTMLParagraphElement>(null);
  const [expanded, setExpanded] = useState(false);
  const [overflows, setOverflows] = useState(false);

  useLayoutEffect(() => {
    const el = textRef.current;
    if (!el) {
      return;
    }
    const measure = () => setOverflows(el.scrollHeight - el.clientHeight > 1);
    measure();

    if (typeof ResizeObserver === 'undefined') {
      return;
    }
    const observer = new ResizeObserver(measure);
    observer.observe(el);
    return () => observer.disconnect();
  }, [text]);

  return (
    <div className={cx('admin-reason', expanded && 'admin-reason--expanded')}>
      <p ref={textRef} className="admin-reason__text">
        {text}
      </p>
      <button
        type="button"
        className={cx('admin-reason__toggle', overflows && 'is-visible')}
        aria-expanded={expanded}
        onClick={() => setExpanded((prev) => !prev)}
      >
        <span className="admin-reason__toggle-label">{expanded ? lessLabel : moreLabel}</span>
        <i className="bi bi-chevron-down admin-reason__toggle-icon" aria-hidden="true" />
      </button>
    </div>
  );
}

export function AdminActionsPage() {
  useDocumentTitle('adminActions.title');
  const { t } = useTranslation('adminActions');
  const { t: tCommon } = useTranslation('common');

  const [searchParams, setSearchParams] = useSearchParams();
  const page = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);

  const filters = useDeferredFilters(FILTER_KEYS);

  const { data, isLoading, isError, error } = useAdminActionsList({
    actionType: filters.applied.actionType,
    actor: filters.applied.actor,
    from: filters.applied.from,
    to: filters.applied.to,
    page,
  });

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

  function handleApply(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    filters.apply();
  }

  function handleDateChange(range: DateRangeValue): void {
    filters.setDraft('from', range.start ?? '');
    filters.setDraft('to', range.end ?? '');
  }

  const hasDateFilter = filters.applied.from !== '' || filters.applied.to !== '';
  const isExactDate =
    hasDateFilter && filters.applied.from !== '' && filters.applied.from === filters.applied.to;
  const nonDateActiveCount = filters.activeKeys.filter((key) => key !== 'from' && key !== 'to').length;
  const activeFilterCount = nonDateActiveCount + (hasDateFilter ? 1 : 0);

  const dateChipLabel = (() => {
    if (!hasDateFilter) {
      return '';
    }
    if (isExactDate) {
      return t('filters.chip.exactDate', { date: formatDisplayDate(filters.applied.from) });
    }
    if (filters.applied.from !== '' && filters.applied.to !== '') {
      return t('filters.chip.rangeDate', {
        from: formatDisplayDate(filters.applied.from),
        to: formatDisplayDate(filters.applied.to),
      });
    }
    if (filters.applied.from !== '') {
      return t('filters.chip.fromDate', { date: formatDisplayDate(filters.applied.from) });
    }
    return t('filters.chip.toDate', { date: formatDisplayDate(filters.applied.to) });
  })();

  const content = data?.content ?? [];
  const isEmpty = !isLoading && content.length === 0;

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} className="admin-header" />

        <AdminTabs
          active="actions"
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

        <section className="admin-panel" aria-labelledby="adminActionsFiltersTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-funnel" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminActionsFiltersTitle" className="admin-panel__title">
                  {t('filters.panel.title')}
                </h2>
                <p className="admin-panel__subtitle">{t('filters.panel.subtitle')}</p>
              </div>
            </div>
            {activeFilterCount > 0 ? (
              <span
                className="admin-panel__count admin-panel__count--accent"
                aria-label={t('filters.panel.countAria')}
              >
                {activeFilterCount}
              </span>
            ) : null}
          </header>
          <div className="admin-panel__body admin-panel__body--padded">
            <form
              onSubmit={handleApply}
              className={cx('admin-filters', filters.dirty && 'admin-filters--pending')}
            >
              <div className="row g-3 align-items-end">
                <div className="col-md-3">
                  <Select
                    id="adminActionsFilterType"
                    label={t('filters.actionType')}
                    placeholder={t('filters.all')}
                    value={filters.draft.actionType}
                    onChange={(event) => filters.setDraft('actionType', event.target.value)}
                    options={ADMIN_ACTION_TYPES.map((type) => ({ value: type, label: t(`type.${type}`) }))}
                  />
                </div>
                <div className="col-md-4 admin-filters__date-range">
                  <DateRangePicker
                    id="adminActionsDateRange"
                    label={t('filters.dateRange')}
                    placeholder={t('filters.dateRangePlaceholder')}
                    value={{ start: filters.draft.from || undefined, end: filters.draft.to || undefined }}
                    onChange={handleDateChange}
                    allowPast
                    allowFuture={false}
                    allowSameDay
                    filterModes
                  />
                </div>
                <div className="col-auto ms-auto">
                  <span className="form-label small fw-semibold admin-filters__label-spacer" aria-hidden="true">
                    &nbsp;
                  </span>
                  <div className="admin-filters__actions">
                    <Button type="submit" text={t('filters.apply')} variant="primary" size="sm" iconClass="bi-funnel-fill" />
                    <Button type="button" text={t('filters.clear')} variant="secondary" size="sm" onClick={filters.clear} />
                  </div>
                </div>
              </div>

              <div className="row g-3 mt-1">
                <div className="col-md-12">
                  <TextInput
                    id="adminActionsFilterActor"
                    label={t('filters.actor')}
                    placeholder={t('filters.actorPlaceholder')}
                    value={filters.draft.actor}
                    onChange={(event) => filters.setDraft('actor', event.target.value)}
                  />
                </div>
              </div>

              {activeFilterCount > 0 ? (
                <div className="admin-filter-summary">
                  <span className="admin-filter-summary__label">
                    {t('filters.active', { count: activeFilterCount })}
                  </span>
                  {filters.applied.actionType ? (
                    <span className="admin-filter-chip">
                      <i className="bi bi-shield-check" aria-hidden="true" />
                      {t('filters.chip.actionType', { value: t(`type.${filters.applied.actionType}`) })}
                      <button
                        type="button"
                        className="admin-filter-chip__remove"
                        aria-label={t('filters.chip.remove', {
                          label: t('filters.chip.actionType', { value: t(`type.${filters.applied.actionType}`) }),
                        })}
                        onClick={() => filters.removeDraft('actionType')}
                      >
                        <i className="bi bi-x" aria-hidden="true" />
                      </button>
                    </span>
                  ) : null}
                  {hasDateFilter ? (
                    <span className="admin-filter-chip">
                      <i className="bi bi-calendar-event" aria-hidden="true" />
                      {dateChipLabel}
                      <button
                        type="button"
                        className="admin-filter-chip__remove"
                        aria-label={t('filters.chip.remove', { label: dateChipLabel })}
                        onClick={() => {
                          filters.removeDraft('from');
                          filters.removeDraft('to');
                        }}
                      >
                        <i className="bi bi-x" aria-hidden="true" />
                      </button>
                    </span>
                  ) : null}
                  {filters.applied.actor ? (
                    <span className="admin-filter-chip">
                      <i className="bi bi-person-badge" aria-hidden="true" />
                      {t('filters.chip.actor', { value: filters.applied.actor })}
                      <button
                        type="button"
                        className="admin-filter-chip__remove"
                        aria-label={t('filters.chip.remove', {
                          label: t('filters.chip.actor', { value: filters.applied.actor }),
                        })}
                        onClick={() => filters.removeDraft('actor')}
                      >
                        <i className="bi bi-x" aria-hidden="true" />
                      </button>
                    </span>
                  ) : null}
                </div>
              ) : null}

              <p className="admin-filters__pending" hidden={!filters.dirty}>
                <i className="bi bi-arrow-repeat" aria-hidden="true" />
                {t('filters.pending')}
              </p>
            </form>
          </div>
        </section>

        <section className="admin-panel" aria-labelledby="adminActionsListTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-clock-history" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminActionsListTitle" className="admin-panel__title">
                  {t('list.title')}
                </h2>
                <p className="admin-panel__subtitle">{t('list.subtitle')}</p>
              </div>
            </div>
            <span className="admin-panel__count" aria-label={t('list.countAria')}>
              {data?.totalCount ?? 0}
            </span>
          </header>
          <div className="admin-panel__body">
            {isLoading ? (
              <PageLoading text={t('loading')} />
            ) : isEmpty ? (
              activeFilterCount > 0 ? (
                <EmptyState
                  icon="bi-funnel"
                  title={t('empty.filtered.title')}
                  description={t('empty.filtered.description')}
                  ctaText={t('empty.filtered.cta')}
                  ctaTo="/admin/actions"
                  compact
                />
              ) : (
                <EmptyState icon="bi-clock-history" title={t('empty.title')} description={t('empty.description')} compact />
              )
            ) : (
              <div className="admin-table-wrap">
                <table className="admin-table">
                  <thead>
                    <tr>
                      <th>{t('column.date')}</th>
                      <th>{t('column.admin')}</th>
                      <th>{t('column.action')}</th>
                      <th>{t('column.target')}</th>
                      <th>{t('column.reason')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {content.map((action: AdminActionDto) => {
                      const autoReason = t(`reasonAuto.${action.actionType}`, { defaultValue: '' });
                      return (
                        <tr key={action.id}>
                          <td className="admin-table__cell-when">{formatDisplayDateTime(action.createdAt)}</td>
                          <td className="admin-table__cell-reporter">{t('adminId', { id: action.adminUserId })}</td>
                          <td>
                            <strong>{t(`type.${action.actionType}`)}</strong>
                          </td>
                          <td>
                            <span className={cx('admin-target-chip', TARGET_CHIP_CLASS[action.targetType])}>
                              <i className={cx('bi', TARGET_ICON[action.targetType])} aria-hidden="true" />
                              {t(TARGET_LABEL_KEY[action.targetType], { id: action.targetId })}
                            </span>
                          </td>
                          <td className="admin-table__cell-reason-col">
                            {action.reason ? (
                              <AdminActionReason text={action.reason} moreLabel={t('reason.more')} lessLabel={t('reason.less')} />
                            ) : autoReason ? (
                              <span className="text-muted">{autoReason}</span>
                            ) : (
                              <span className="text-muted">{t('reason.none')}</span>
                            )}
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
