// AdminReportsRepeatedPage — S-F3.3, `/admin/reports/repeated` (`04 V5 §4`, `05 §S-F3.3`).
//
// Guard: ADMIN (`/admin/**` -> `hasRole("ADMIN")` en el backend; el `ProtectedRoute role="ADMIN"`
// de esta ruta es solo UX, `04 §1.6`). Sin estado-en-URL: son rankings completos, no hay
// paginación ni filtros en esta vista (`05 §S-F3.3`).
//
// Paridad no obvia con el JSP legacy (`admin/reports-repeated.jsp`):
// - La fila `#1` de cada leaderboard lleva el modificador `admin-leaderboard__row--top`.
// - Cada fila de PRODUCTOS tiene DOS CTAs: el botón icon-only "ver" (abre el modal con el detalle
//   completo de esa fila) y el botón primario "abrir dashboard" (navega a
//   `/admin/reports/by-product/{id}`). Las filas de PROVEEDORES solo tienen el botón "ver" — no
//   existe un dashboard equivalente para proveedores.
// - Empty state de 3 niveles: si AMBOS leaderboards están vacíos se muestra un único empty-state
//   grande con CTA de vuelta al dashboard normal; si solo uno está vacío, esa columna muestra un
//   empty-state compacto y la otra columna sigue mostrando su ranking.
// - Asimetría deliberada replicada del JSP: la columna de PRODUCTOS siempre muestra el header
//   del leaderboard (ícono + título + pastilla de conteo) incluso cuando está vacía — el
//   empty-state compacto se renderiza DENTRO de `.admin-leaderboard`. La columna de PROVEEDORES,
//   en cambio, omite el wrapper `.admin-leaderboard` (y su header) por completo cuando está
//   vacía — el empty-state compacto queda solo, sin chrome de leaderboard alrededor. Esto no es
//   un bug de este port: es exactamente lo que hace `reports-repeated.jsp` hoy (ver `<c:choose>`
//   de cada columna) y `D-25` documenta que esta pantalla no corrige comportamiento preexistente.
//
// Un solo modal montado a la vez (estado local `modal`), en vez de "una instancia de
// AdminReportsListModal por fila" como en la JSP legacy (que usa N modales Bootstrap con
// `data-bs-toggle`/`data-bs-target` por id) — `AdminReportsListModal` ya es `open`-controlled
// (sin portal ni foco atrapado, mismo patrón que `ConfirmModal`/`FeedbackModal`), así que el
// equivalente React idiomático es una sola instancia cuyo contenido cambia según qué fila se
// clickeó; el contrato observable (qué reportes muestra el modal de cada fila) es idéntico.
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { AdminTabs } from '../../components/AdminTabs';
import { ReportsSubTabs } from '../../components/ReportsSubTabs';
import { EmptyState } from '../../components/EmptyState';
import { ErrorPage } from '../../components/ErrorPage';
import { AdminReportsListModal } from '../../components/AdminReportsListModal';
import type { ReportData } from '../../components/AdminReportItem';
import { errorPageProps } from '../../api/client';
import {
  useRepeatedProductReports,
  useRepeatedProviderReports,
} from '../../api/queries/adminReportsRepeated';
import type {
  RepeatedProductGroupDto,
  RepeatedProviderGroupDto,
  RepeatedReportEntryDto,
} from '../../api/queries/adminReportsRepeated';
import { useDocumentTitle } from '../useDocumentTitle';
import { cx } from '../../lib/cx';

const PLACEHOLDER_IMAGE = `${import.meta.env.BASE_URL}assets/images/product-placeholder.jpg`;

function imageUrl(imageId: number | null): string | undefined {
  return imageId != null ? `/api/images/${imageId}` : undefined;
}

/** `dd/MM/yyyy HH:mm`, same fixed (non-locale-aware) pattern as `pawfn:fmtDateTime`. */
function formatDateTime(iso: string): string {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(date.getDate())}/${pad(date.getMonth() + 1)}/${date.getFullYear()} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

type ModalState =
  | { kind: 'product'; group: RepeatedProductGroupDto }
  | { kind: 'provider'; group: RepeatedProviderGroupDto }
  | null;

export function AdminReportsRepeatedPage() {
  useDocumentTitle('adminReportsRepeated.title');
  const { t } = useTranslation('adminReportsRepeated');
  const { t: tCommon } = useTranslation('common');

  const {
    data: productGroupsData,
    isLoading: isProductsLoading,
    isError: isProductsError,
    error: productsError,
  } = useRepeatedProductReports();
  const {
    data: providerGroupsData,
    isLoading: isProvidersLoading,
    isError: isProvidersError,
    error: providersError,
  } = useRepeatedProviderReports();

  const [modal, setModal] = useState<ModalState>(null);

  const isLoading = isProductsLoading || isProvidersLoading;
  // A failed leaderboard request must not be indistinguishable from "no repeated reports" — an
  // error renders `ErrorPage`, never the empty state (review finding, S-F3.3).
  const isError = isProductsError || isProvidersError;
  const productGroups = productGroupsData ?? [];
  const providerGroups = providerGroupsData ?? [];
  const bothEmpty = !isLoading && productGroups.length === 0 && providerGroups.length === 0;

  if (isError) {
    return <ErrorPage {...(errorPageProps(productsError ?? providersError) ?? { code: 500 })} />;
  }

  function toReportData(entry: RepeatedReportEntryDto): ReportData {
    return {
      id: entry.id,
      statusName: entry.status,
      statusLabel: t(`status.${entry.status}`),
      dateText: formatDateTime(entry.createdAt),
      productTitle: entry.productTitle,
      productTo: `/products/${entry.productId}`,
      productImageUrl: imageUrl(entry.productImageId),
      reporterEmail: entry.reporterEmail,
      reporterAvatarUrl: imageUrl(entry.reporterProfilePictureImageId),
      reasonName: entry.reason,
      reasonLabel: t(`reason.${entry.reason}`),
      comment: entry.comments ?? undefined,
    };
  }

  const modalTitle =
    modal?.kind === 'product'
      ? t('modal.title.product', { title: modal.group.productTitle })
      : modal?.kind === 'provider'
        ? t('modal.title.provider', { email: modal.group.providerEmail })
        : '';
  const modalSubtitle =
    modal?.kind === 'product'
      ? t('modal.subtitle.product', { id: modal.group.productId, count: modal.group.reportCount })
      : modal?.kind === 'provider'
        ? t('modal.subtitle.provider', { id: modal.group.providerId, count: modal.group.reportCount })
        : '';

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
          active="repeated"
          ariaLabel={t('subTabs.aria')}
          labels={{ dashboard: t('tab.dashboard'), repeated: t('tab.repeated') }}
          className="mb-3"
        />

        {bothEmpty ? (
          <EmptyState
            icon="bi-shield-check"
            title={t('empty.title')}
            description={t('empty.description')}
            ctaText={t('empty.cta')}
            ctaTo="/admin/reports"
          />
        ) : !isLoading ? (
          <div className="row g-4">
            <div className="col-12 col-lg-6">
              <div className="admin-leaderboard">
                <header className="admin-leaderboard__header">
                  <h2 className="admin-leaderboard__title">
                    <i className="bi bi-box-seam" aria-hidden="true" />
                    {t('products.title')}
                  </h2>
                  <span className="admin-leaderboard__count-pill">{productGroups.length}</span>
                </header>
                {productGroups.length === 0 ? (
                  <EmptyState
                    icon="bi-shield-check"
                    title={t('products.empty.title')}
                    description={t('products.empty.description')}
                    compact
                  />
                ) : (
                  <ol className="admin-leaderboard__list">
                    {productGroups.map((group, index) => (
                      <li
                        key={group.productId}
                        className={cx('admin-leaderboard__row', index === 0 && 'admin-leaderboard__row--top')}
                      >
                        <span className="admin-leaderboard__rank">#{index + 1}</span>
                        {group.productImageId != null ? (
                          <img
                            className="admin-leaderboard__cover"
                            src={imageUrl(group.productImageId)}
                            alt={group.productTitle}
                          />
                        ) : (
                          <img
                            className="admin-leaderboard__cover admin-leaderboard__cover--placeholder"
                            src={PLACEHOLDER_IMAGE}
                            alt=""
                          />
                        )}
                        <div className="admin-leaderboard__main">
                          <span className="admin-leaderboard__name">
                            <Link to={`/admin/reports/by-product/${group.productId}`}>{group.productTitle}</Link>
                          </span>
                          <span className="admin-leaderboard__sub">{t('row.id', { id: group.productId })}</span>
                        </div>
                        <span className="admin-leaderboard__count">
                          {group.reportCount}
                          <span className="admin-leaderboard__count-label">
                            {t('count', { count: group.reportCount })}
                          </span>
                        </span>
                        <button
                          type="button"
                          className="btn btn-custom btn-outline-custom btn-sm-custom admin-leaderboard__view-btn"
                          title={t('modal.trigger')}
                          aria-label={t('modal.trigger')}
                          onClick={() => setModal({ kind: 'product', group })}
                        >
                          <i className="bi bi-eye-fill btn-custom__icon" aria-hidden="true" />
                        </button>
                        <Link
                          to={`/admin/reports/by-product/${group.productId}`}
                          className="btn btn-custom btn-primary-custom btn-sm-custom admin-leaderboard__view-btn"
                        >
                          <span className="admin-leaderboard__view-btn-label">{t('byProduct.openDashboard')}</span>
                          <i className="bi bi-arrow-right btn-custom__icon" aria-hidden="true" />
                        </Link>
                      </li>
                    ))}
                  </ol>
                )}
              </div>
            </div>

            <div className="col-12 col-lg-6">
              {providerGroups.length === 0 ? (
                <EmptyState
                  icon="bi-shield-check"
                  title={t('providers.empty.title')}
                  description={t('providers.empty.description')}
                  compact
                />
              ) : (
                <div className="admin-leaderboard">
                  <header className="admin-leaderboard__header">
                    <h2 className="admin-leaderboard__title">
                      <i className="bi bi-person-badge" aria-hidden="true" />
                      {t('providers.title')}
                    </h2>
                    <span className="admin-leaderboard__count-pill">{providerGroups.length}</span>
                  </header>
                  <ol className="admin-leaderboard__list">
                    {providerGroups.map((group, index) => (
                      <li
                        key={group.providerId}
                        className={cx('admin-leaderboard__row', index === 0 && 'admin-leaderboard__row--top')}
                      >
                        <span className="admin-leaderboard__rank">#{index + 1}</span>
                        {group.providerProfilePictureImageId != null ? (
                          <img
                            className="admin-leaderboard__avatar"
                            src={imageUrl(group.providerProfilePictureImageId)}
                            alt={group.providerEmail}
                          />
                        ) : (
                          <span className="admin-leaderboard__avatar admin-leaderboard__avatar--placeholder" aria-hidden="true">
                            <i className="bi bi-person-fill" />
                          </span>
                        )}
                        <div className="admin-leaderboard__main">
                          <span className="admin-leaderboard__name">{group.providerEmail}</span>
                          <span className="admin-leaderboard__sub">{t('row.id', { id: group.providerId })}</span>
                        </div>
                        <span className="admin-leaderboard__count">
                          {group.reportCount}
                          <span className="admin-leaderboard__count-label">
                            {t('count', { count: group.reportCount })}
                          </span>
                        </span>
                        <button
                          type="button"
                          className="btn btn-custom btn-outline-custom btn-sm-custom admin-leaderboard__view-btn"
                          title={t('modal.trigger')}
                          aria-label={t('modal.trigger')}
                          onClick={() => setModal({ kind: 'provider', group })}
                        >
                          <i className="bi bi-eye-fill btn-custom__icon" aria-hidden="true" />
                          <span className="admin-leaderboard__view-btn-label">{t('modal.trigger')}</span>
                        </button>
                      </li>
                    ))}
                  </ol>
                </div>
              )}
            </div>
          </div>
        ) : null}
      </div>

      {modal ? (
        <AdminReportsListModal
          open
          onClose={() => setModal(null)}
          title={modalTitle}
          subtitle={modalSubtitle}
          reports={modal.group.reports.map(toReportData)}
          showProductColumn={modal.kind === 'provider'}
          headerCoverImageUrl={modal.kind === 'product' ? imageUrl(modal.group.productImageId) : undefined}
          headerAvatarUrl={modal.kind === 'provider' ? imageUrl(modal.group.providerProfilePictureImageId) : undefined}
          reportTo={(reportId) => `/admin/reports/${reportId}`}
          closeLabel={t('modal.close')}
          emptyLabel={t('modal.empty')}
          productLabel={t('item.product')}
          reporterLabel={t('item.reporter')}
          reasonRowLabel={t('item.reason')}
          commentsLabel={t('item.comments')}
          viewDetailLabel={t('item.viewDetail')}
        />
      ) : null}
    </section>
  );
}
