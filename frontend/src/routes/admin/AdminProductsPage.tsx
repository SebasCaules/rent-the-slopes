// AdminProductsPage — S-F3.1, `/admin/products` (`04 V5 §2`, `05 §S-F3.1`).
//
// Guard: ADMIN (autoridad real = backend `/admin/**` -> `hasRole("ADMIN")`; el
// `ProtectedRoute role="ADMIN"` de esta ruta es solo UX, `04 §1.6`).
//
// Filtros: 4 claves staged vía `useDeferredFilters` (S-F3.0) — `status`/`category`/
// `titleQuery`/`providerQuery` — mismo patrón "chips + Aplicar" que
// `assets/js/admin-filters.js` (ver `AdminReportsPage.tsx`, misma familia S-F3.*):
// editar un `<select>`/input o quitar un chip solo STAGEA el cambio (`draft`), nunca
// dispara la query; el cambio se compromete (`applied`) recién al tocar "Aplicar",
// que además resetea `page` a 1 (mismo `<input type="hidden" name="page" value="1">`
// del form legacy). El dropdown de estado excluye `DELETED` de las opciones
// (`AdminController.listProducts` filtra `ProductStatus.values()` sin `DELETED` —
// coherente con que `ProductJpaDao.findByCriteria(AdminProductCriteria)` excluye
// `DELETED` incondicionalmente, así que ese filtro nunca podría matchear nada).
//
// Datos: `ProductDto` no viaja denormalizado con el proveedor (`00 R15`, mismo
// principio que `ReportDto`) — cada fila resuelve su `providerId` en PARALELO vía
// `useAdminProductProviders` (`useQueries`, nunca un loop secuencial), ver
// `api/queries/adminProducts.ts`. El código/ubicación se resuelve contra
// `useCatalogLocations()` igual que `CatalogPage`/`HistoryPage`/`ReceivedDashboardPage`
// (mismo helper `locationLabel`, copia privada por pantalla — no se comparte).
//
// Fila -> navega al detalle salvo click en la celda de estado o de acciones
// (`closest()`-guard, igual que `admin-table tbody tr[data-href]` + el listener JS
// legacy). El `data-href` se conserva como atributo del `<tr>` únicamente para que el
// CSS existente (`.admin-table tbody tr[data-href]:hover`, `cursor:pointer`) seleccione
// la fila — la navegación real la hace `useNavigate()`, no una recarga de página.
import type { MouseEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { PageHeader } from '../../components/PageHeader';
import { AdminTabs } from '../../components/AdminTabs';
import { Select } from '../../components/Select';
import { TextInput } from '../../components/TextInput';
import { Button } from '../../components/Button';
import { EmptyState } from '../../components/EmptyState';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { Pagination } from '../../components/Pagination';
import { AdminProductStatusMenu } from '../../components/AdminProductStatusMenu';
import { useToast } from '../../components/ToastProvider';
import { errorPageProps } from '../../api/client';
import { useDeferredFilters } from '../../hooks/useDeferredFilters';
import {
  useAdminProductProviders,
  useAdminProductsList,
  useDeleteAdminProduct,
  useSetAdminProductStatus,
} from '../../api/queries/adminProducts';
import { generalError, parseApiErrors } from '../../api/queries/users';
import { useCatalogLocations } from '../../api/queries/catalog';
import type { CatalogLocationOption } from '../../api/queries/catalog';
import { CATEGORIES, CATEGORY_SLUG, PRODUCT_STATUSES, PRODUCT_STATUS_SLUG, ProductStatus } from '../../lib/domain';
import { useDocumentTitle } from '../useDocumentTitle';

const FILTER_KEYS = ['status', 'category', 'titleQuery', 'providerQuery'] as const;

/** Mirrors `AdminController.listProducts`'s `statusOptions` (`ProductStatus.values()` minus `DELETED`). */
const STATUS_FILTER_VALUES = PRODUCT_STATUSES.filter((status) => status !== ProductStatus.DELETED);

/** Resolves a raw `Location` code to its city name — private copy per screen, same as `CatalogPage`/`HistoryPage`/`ReceivedDashboardPage`. */
function locationLabel(rawLocation: string, locations: CatalogLocationOption[]): string {
  const match = locations.find(
    (location) => location.slug.toUpperCase() === rawLocation || location.city.toUpperCase() === rawLocation,
  );
  return match ? match.city : rawLocation;
}

export function AdminProductsPage() {
  useDocumentTitle('adminProducts.title');
  const { t } = useTranslation('adminProducts');
  const { t: tCommon } = useTranslation('common');
  const navigate = useNavigate();
  const { show: showToast } = useToast();

  const [searchParams, setSearchParams] = useSearchParams();
  const page = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);

  const filters = useDeferredFilters(FILTER_KEYS, 'page');
  const { applied, draft, dirty, activeKeys, setDraft, removeDraft, apply, clear } = filters;

  const { data, isLoading, isError, error } = useAdminProductsList(applied, page);
  const content = data?.content ?? [];
  const providerById = useAdminProductProviders(content.map((p) => p.providerId));
  const { data: locations = [] } = useCatalogLocations();

  const setStatus = useSetAdminProductStatus();
  const deleteProduct = useDeleteAdminProduct();

  if (isError) {
    return <ErrorPage {...(errorPageProps(error) ?? { code: 500 })} />;
  }

  const hasFilters = activeKeys.length > 0;
  const isEmpty = !isLoading && content.length === 0;

  // `useSetAdminProductStatus`/`useDeleteAdminProduct` have no built-in error handling
  // (they only patch/prune the cache `onSuccess`, `api/queries/adminProducts.ts`) — a
  // rejected mutation (e.g. a stale-cache resume attempt the backend's
  // `MissingPickupSpotException`/409 guard rejects, `ProductServiceImpl.updateStatus`)
  // would otherwise fail silently with zero admin-visible feedback. Same
  // `generalError(parseApiErrors(...)) ?? <fallback>` toast convention as
  // `AdminLocationsPage`'s `conflictMessage`.
  function reportMutationError(error: unknown): void {
    showToast(generalError(parseApiErrors(error)) ?? t('error.generic'), 'error');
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

  function handleRowClick(event: MouseEvent<HTMLTableRowElement>, href: string): void {
    const targetEl = event.target as HTMLElement;
    if (targetEl.closest('.admin-table__cell-status') || targetEl.closest('.admin-table__cell-actions')) {
      return;
    }
    navigate(href);
  }

  const statusOptions = STATUS_FILTER_VALUES.map((status) => ({
    value: status,
    label: t(`enum.status.${PRODUCT_STATUS_SLUG[status]}`),
  }));
  const categoryOptions = CATEGORIES.map((category) => ({
    value: category,
    label: t(`enum.category.${CATEGORY_SLUG[category]}`),
  }));

  const chipText = (key: string): string => {
    switch (key) {
      case 'status':
        return t('filters.chip.status', { value: t(`enum.status.${PRODUCT_STATUS_SLUG[applied.status as ProductStatus] ?? applied.status.toLowerCase()}`) });
      case 'category':
        return t('filters.chip.category', { value: t(`enum.category.${CATEGORY_SLUG[applied.category as keyof typeof CATEGORY_SLUG] ?? applied.category.toLowerCase()}`) });
      case 'titleQuery':
        return t('filters.chip.titleQuery', { value: applied.titleQuery });
      case 'providerQuery':
        return t('filters.chip.providerQuery', { value: applied.providerQuery });
      default:
        return '';
    }
  };

  const chipIcon: Record<string, string> = {
    status: 'bi-circle-fill',
    category: 'bi-tag',
    titleQuery: 'bi-search',
    providerQuery: 'bi-person-badge',
  };

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} className="admin-header" />

        <AdminTabs
          active="products"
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

        <section className="admin-panel" aria-labelledby="adminProductsFiltersTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-funnel" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminProductsFiltersTitle" className="admin-panel__title">
                  {t('filters.panelTitle')}
                </h2>
                <p className="admin-panel__subtitle">{t('filters.panelSubtitle')}</p>
              </div>
            </div>
            {hasFilters ? (
              <span className="admin-panel__count admin-panel__count--accent" aria-label={t('panelCountAria')}>
                {activeKeys.length}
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
                    id="filterCategory"
                    label={t('filters.category')}
                    options={categoryOptions}
                    placeholder={t('filters.all')}
                    value={draft.category}
                    onChange={(event) => setDraft('category', event.target.value)}
                  />
                </div>
                <div className="col-md-4">
                  <TextInput
                    id="filterTitleQuery"
                    label={t('filters.titleQuery')}
                    placeholder={t('filters.titleQueryPlaceholder')}
                    value={draft.titleQuery}
                    onChange={(event) => setDraft('titleQuery', event.target.value)}
                  />
                </div>
                <div className="col-md-2">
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
                <div className="col-md-12">
                  <TextInput
                    id="filterProviderQuery"
                    label={t('filters.providerQuery')}
                    placeholder={t('filters.providerQueryPlaceholder')}
                    value={draft.providerQuery}
                    onChange={(event) => setDraft('providerQuery', event.target.value)}
                  />
                </div>
              </div>

              {hasFilters ? (
                <div className="admin-filter-summary">
                  <span className="admin-filter-summary__label">
                    {activeKeys.length === 1 ? t('filters.activeOne') : t('filters.activeMany', { count: activeKeys.length })}
                  </span>
                  {activeKeys.map((key) => {
                    const text = chipText(key);
                    return (
                      <span key={key} className="admin-filter-chip">
                        <i className={`bi ${chipIcon[key]}`} aria-hidden="true" />
                        {text}
                        <button
                          type="button"
                          className="admin-filter-chip__remove"
                          aria-label={t('filters.chip.remove', { value: text })}
                          title={t('filters.chip.remove', { value: text })}
                          onClick={() => removeDraft(key)}
                        >
                          <i className="bi bi-x" aria-hidden="true" />
                        </button>
                      </span>
                    );
                  })}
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

        <section className="admin-panel" aria-labelledby="adminProductsListTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-box-seam" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminProductsListTitle" className="admin-panel__title">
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
                  title={t('empty.filteredTitle')}
                  description={t('empty.filteredDescription')}
                  ctaText={t('empty.filteredCta')}
                  ctaTo="/admin/products"
                  compact
                />
              ) : (
                <EmptyState icon="bi-box-seam" title={t('empty.title')} description={t('empty.description')} compact />
              )
            ) : (
              <div className="admin-table-wrap">
                <table className="admin-table admin-table--products">
                  <thead>
                    <tr>
                      <th className="admin-table__cell-thumb-col" aria-label={t('column.thumbAria')}>
                        &nbsp;
                      </th>
                      <th className="admin-table__cell-id">{t('column.id')}</th>
                      <th>{t('column.title')}</th>
                      <th>{t('column.provider')}</th>
                      <th className="admin-table__cell-status-col">{t('column.status')}</th>
                      <th className="admin-table__cell-actions">{t('column.actions')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {content.map((product) => {
                      const detailUrl = `/products/${product.id}`;
                      const provider = providerById.get(product.providerId);
                      const firstImageId = product.imageIds.length > 0 ? product.imageIds[0] : null;
                      const categorySlug = CATEGORY_SLUG[product.category as keyof typeof CATEGORY_SLUG] ?? product.category.toLowerCase();
                      const statusSlug = PRODUCT_STATUS_SLUG[product.status as ProductStatus] ?? product.status.toLowerCase();

                      return (
                        <tr
                          key={product.id}
                          data-href={detailUrl}
                          onClick={(event) => handleRowClick(event, detailUrl)}
                        >
                          <td className="admin-table__cell-thumb-col">
                            {firstImageId != null ? (
                              <img src={`/api/images/${firstImageId}`} alt="" className="admin-product-thumb" />
                            ) : (
                              <span className="admin-product-thumb admin-product-thumb--placeholder" aria-hidden="true">
                                <i className="bi bi-image" />
                              </span>
                            )}
                          </td>
                          <td className="admin-table__cell-id">#{product.id}</td>
                          <td className="admin-table__cell-title">
                            <span className="admin-table__title-link">{product.title}</span>
                            <small>
                              {t(`enum.category.${categorySlug}`)} &middot; {locationLabel(product.location, locations)}
                            </small>
                          </td>
                          <td className="admin-table__cell-provider">
                            {provider ? (
                              <>
                                {provider.name}&nbsp;{provider.surname}
                                <small>{provider.email}</small>
                              </>
                            ) : (
                              <span className="text-muted">#{product.providerId}</span>
                            )}
                          </td>
                          <td className="admin-table__cell-status">
                            <AdminProductStatusMenu
                              status={product.status}
                              statusLabel={t(`enum.status.${statusSlug}`)}
                              statusModifier={statusSlug}
                              actionsAriaLabel={t('status.actionsAria')}
                              reviewAriaLabel={t('status.reviewAria')}
                              reviewHref={`/admin/reports/by-product/${product.id}`}
                              pauseLabel={t('action.pause')}
                              resumeLabel={t('action.resume')}
                              deleteLabel={t('action.delete')}
                              pauseTitle={t('pause.title')}
                              pauseBody={t('pause.body')}
                              pauseConfirmText={t('pause.confirm')}
                              pauseCancelText={t('pause.cancel')}
                              deleteTitle={t('delete.title')}
                              deleteBody={t('delete.body')}
                              deleteConfirmText={t('delete.confirm')}
                              deleteCancelText={t('delete.cancel')}
                              onPause={() =>
                                setStatus.mutate({ id: product.id, status: 'PAUSED' }, { onError: reportMutationError })
                              }
                              onResume={() =>
                                setStatus.mutate({ id: product.id, status: 'ACTIVE' }, { onError: reportMutationError })
                              }
                              onDelete={() => deleteProduct.mutate(product.id, { onError: reportMutationError })}
                            />
                          </td>
                          <td className="admin-table__cell-actions">
                            <Button text={t('action.view')} variant="outline" size="sm" to={detailUrl} iconClass="bi-eye-fill" />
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
