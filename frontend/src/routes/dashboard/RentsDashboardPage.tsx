// RentsDashboardPage — `/dashboard/rents`, S-F2.1 (`04 V4 §1`, `05 §S-F2.1`).
//
// Guard: USER autenticado (cualquier rol) — es el propio dashboard del renter logueado.
// Backend real: sin `@PreAuthorize` explícito en `DashboardController.myRents`, el filtro
// `role=renter` ya acota a `loggedUser.id` server-side; no hay ownership adicional que
// chequear acá (`04 §1`).
//
// Estado-en-URL: `filter` (cambiar de tab resetea `page` a 1) + `page` (cambiar de página
// conserva `filter`).
//
// Agrupamiento (`04 §1` "Paridad no obvia"): Activas/Finalizadas se agrupan client-side con
// `lib/rentDashboard.ts` (`groupActiveRents`/`groupFinishedRents`) a partir de
// `rentStatus`/`finished` de cada `RentDto` — el backend REST ya no pre-agrupa (era
// `RentDashboardView.groupedRows` en el MVC legacy). Activas NO pagina (JSP: "suele caber");
// Finalizadas sí. Caducadas/Rechazadas son grilla plana con paginación — SIN sub-tabs (un plan
// histórico las mencionaba, pero el código MVC actual no las tiene; no se replican acá).
//
// tabCounts: no hay endpoint de "conteo por categoría" (`04 §1` open question) — se piden las
// 4 combinaciones de `filter` con `page=1` y se lee `X-Total-Count` de cada una
// (`useRentDashboardTabCounts`, `api/queries/rentsDashboard.ts`). El total "de verdad" del
// dashboard (para decidir "sin reservas en absoluto" y para pluralizar el sustantivo del
// contador) es la SUMA de las 4 — nunca el total de la tab seleccionada.
//
// rentStateError: si el usuario llega desde la pantalla de manage tras una transición de rent
// rechazada (`?rentStateError=true`), se muestra como toast global (mismo mecanismo que
// `rts-flash` en `rents-list.jsp:40`, pero vía `ToastProvider` en vez de un `<span class="d-none">`)
// y se limpia el query param para que un refresh no lo repita.
//
// Layout/wiring compartidos con `ReceivedDashboardPage` viven en `RentDashboardView` (S-10) —
// este archivo solo resuelve i18n, arma las tabs/rows y el `renderCard` de este rol.
import { useEffect, useMemo, useRef } from 'react';
import { useLocation, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { RentDashboardView } from '../../components/RentDashboardView';
import type { RentTab } from '../../components/RentTabs';
import { RentCard } from '../../components/RentCard';
import type { RentCardData } from '../../components/RentCard';
import { PageLoading } from '../../components/PageLoading';
import { ErrorPage } from '../../components/ErrorPage';
import { useToast } from '../../components/ToastProvider';
import { useDocumentTitle } from '../useDocumentTitle';
import { errorPageProps } from '../../api/client';
import {
  RENT_DASHBOARD_FILTER_SLUGS,
  rentDashboardFilterFromSlugOrDefault,
  useRentDashboardTabCounts,
  useRentsDashboardPage,
} from '../../api/queries/rentsDashboard';
import type { RentDashboardFilter, RentDto } from '../../api/queries/rentsDashboard';
import { useCatalogLocations } from '../../api/queries/catalog';
import type { CatalogLocationOption } from '../../api/queries/catalog';
import { groupActiveRents, groupFinishedRents } from '../../lib/rentDashboard';
import { CURRENCY_SLUG, RENT_STATUS_SLUG } from '../../lib/domain';
import type { RentStatus } from '../../lib/domain';

const GROUPED_FILTERS = new Set<RentDashboardFilter>(['activas', 'finalizadas']);
const PAGINATED_GROUPED_FILTERS = new Set<RentDashboardFilter>(['finalizadas']);

/**
 * `rentCard.outcome.*` statuses (`RentCard`'s `outcomeLabels`) — every status except the 4
 * ACTIVE-category ones (PENDING/APPROVED/PAYMENT_PENDING/RETURN_PENDING), which never show a
 * banner (S-12 fix: `RETURN_PENDING` used to be listed here too, contradicting this exact
 * comment — dead computation, since `RentCard` never reads `outcomeLabels.RETURN_PENDING`).
 */
const OUTCOME_STATUSES: RentStatus[] = [
  'PAYMENT_ACCEPTED',
  'EXPIRED',
  'PAYMENT_ACCEPTANCE_EXPIRED',
  'REJECTED',
  'CANCELLED',
  'PAYMENT_CANCELLED',
  'RETURNED',
  'RETURN_LATE',
];

/** ISO `YYYY-MM-DD` -> `dd/MM/yyyy` (`pawfn:fmtDate` equivalent for the view layer, `docs/views-and-jsp.md`). */
function formatDisplayDate(isoDate: string): string {
  const [year, month, day] = isoDate.split('-');
  return year && month && day ? `${day}/${month}/${year}` : isoDate;
}

/** Resolves a raw `Location` code to its display city, same pattern as `CatalogPage.locationLabel`. */
function locationLabel(rawLocation: string, locations: CatalogLocationOption[]): string {
  const match = locations.find(
    (location) => location.slug.toUpperCase() === rawLocation || location.city.toUpperCase() === rawLocation,
  );
  return match ? match.city : rawLocation;
}

export function RentsDashboardPage() {
  useDocumentTitle('dashboardRents.title');
  const { t } = useTranslation('dashboardRents');
  const { t: tRentCard } = useTranslation('rentCard');
  const { t: tProductCard } = useTranslation('productCard');
  const { show: showToast } = useToast();
  const location = useLocation();

  const [searchParams, setSearchParams] = useSearchParams();
  const filter = rentDashboardFilterFromSlugOrDefault(searchParams.get('filter'));
  const rawPage = Number.parseInt(searchParams.get('page') ?? '1', 10);
  const page = Number.isFinite(rawPage) && rawPage >= 1 ? rawPage : 1;

  const {
    data,
    isLoading: contentLoading,
    isError: isContentError,
    error: contentError,
  } = useRentsDashboardPage('renter', filter, page);
  const {
    counts,
    totalCount: grandTotal,
    isLoading: countsLoading,
    isError: isCountsError,
    error: countsError,
  } = useRentDashboardTabCounts('renter');
  const { data: locations = [] } = useCatalogLocations();

  // Consume `?rentStateError=true` exactly once, then strip it from the URL so a refresh
  // doesn't re-show the toast.
  const stateErrorConsumedRef = useRef(false);
  useEffect(() => {
    if (stateErrorConsumedRef.current) {
      return;
    }
    if (searchParams.get('rentStateError') === 'true') {
      stateErrorConsumedRef.current = true;
      showToast(t('flash.stateError'), 'error');
      const next = new URLSearchParams(searchParams);
      next.delete('rentStateError');
      setSearchParams(next, { replace: true });
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchParams]);

  function handleSelectTab(slug: string): void {
    const next = new URLSearchParams(searchParams);
    next.set('filter', slug);
    next.set('page', '1');
    setSearchParams(next);
  }

  /** Real per-tab href (S-14): same query string a click would produce, so right-click/middle-click/copy work. */
  function tabHref(slug: string): string {
    const next = new URLSearchParams(searchParams);
    next.set('filter', slug);
    next.set('page', '1');
    return `${location.pathname}?${next.toString()}`;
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

  // `rentCard.outcome.*` per status x role — mirrors `DEFAULT_OUTCOME_LABELS` in `RentCard.tsx`
  // but resolved through i18n instead of hardcoded Spanish.
  const outcomeLabels = useMemo(
    () =>
      Object.fromEntries(
        OUTCOME_STATUSES.map((status) => [
          status,
          {
            renter: tRentCard(`outcome.${RENT_STATUS_SLUG[status]}.renter`),
            provider: tRentCard(`outcome.${RENT_STATUS_SLUG[status]}.provider`),
          },
        ]),
      ) as Partial<Record<RentStatus, Record<'renter' | 'provider', string>>>,
    [tRentCard],
  );

  // A failed fetch must not be indistinguishable from "no rents at all" — it renders
  // `ErrorPage`, never the empty state (DS-02). The guard aggregates the content query and the
  // 4 tab-count queries (`useRentDashboardTabCounts` surfaces them via its `combine`).
  if (isContentError || isCountsError) {
    return <ErrorPage {...(errorPageProps(contentError ?? countsError) ?? { code: 500 })} />;
  }

  if (contentLoading) {
    return <PageLoading text={t('loading')} />;
  }

  function toCardData(rent: RentDto): RentCardData {
    return {
      productTitle: rent.productTitle,
      imageUrls: rent.productImageIds.map((imageId) => `/api/images/${imageId}`),
      periodFromText: formatDisplayDate(rent.rentFrom),
      periodToText: formatDisplayDate(rent.rentTo),
      otherPartyName: rent.otherUser,
      totalAmount: rent.priceAtRentTime,
      currencySymbol: t(`currencySymbol.${CURRENCY_SLUG[rent.currency]}`),
      status: rent.rentStatus,
      finished: rent.finished,
      location: locationLabel(rent.location, locations),
      canReview: rent.canReview,
      productId: rent.productId,
    };
  }

  function renderRentCard(rent: RentDto) {
    return (
      <div className="col-12 col-sm-6 col-xl-4 mb-4" key={rent.rentId}>
        <RentCard
          rent={toCardData(rent)}
          role="renter"
          to={`/rents/${rent.rentId}`}
          reviewTo={`/rents/${rent.rentId}/review`}
          rentAgainTo={`/products/${rent.productId}`}
          outcomeLabels={outcomeLabels}
          confirmedUpcomingText={tRentCard('outcome.confirmed-upcoming.renter')}
          periodFromText={tRentCard('from')}
          periodToText={tRentCard('to')}
          ownerText={tRentCard('owner')}
          bookAgainText={tRentCard('bookAgain')}
          menuAriaText={tRentCard('menuAria')}
          ctaUploadPaymentText={tRentCard('cta.uploadPayment')}
          ctaReviewPaymentText={tRentCard('cta.reviewPayment')}
          ctaLeaveReviewText={tRentCard('cta.leaveReview')}
          ctaConfirmReturnText={tRentCard('cta.confirmReturn')}
          infoAwaitingResponseText={tRentCard('info.awaitingResponse')}
          infoAwaitingPaymentText={tRentCard('info.awaitingPayment')}
          infoAwaitingApprovalText={tRentCard('info.awaitingApproval')}
          infoPaymentInReviewText={tRentCard('info.paymentInReview')}
          infoIconAriaText={tRentCard('info.iconAria')}
          prevText={tProductCard('prev')}
          nextText={tProductCard('next')}
        />
      </div>
    );
  }

  const tabs: RentTab[] = RENT_DASHBOARD_FILTER_SLUGS.map((slug) => ({
    slug,
    label: t(`tabs.${slug}`),
    count: counts[slug] ?? 0,
  }));

  const content = data?.content ?? [];
  const shownCount = data?.totalCount ?? 0;
  // Gate on `!countsLoading` so a still-loading grand total (0 until the 4 tab-count
  // requests resolve) never flashes the "no rents at all" empty state before it's known.
  const isEmptyDashboard = !countsLoading && grandTotal === 0;
  const countText = t('counter.filtered', { count: grandTotal, shown: shownCount });

  const isGrouped = GROUPED_FILTERS.has(filter);
  const rows = filter === 'activas' ? groupActiveRents(content) : filter === 'finalizadas' ? groupFinishedRents(content) : [];
  // Activas never paginates (JSP: "suele caber"); Finalizadas does.
  const showGroupedPagination = data != null && PAGINATED_GROUPED_FILTERS.has(filter);

  return (
    <RentDashboardView
      title={t('title')}
      subtitle={t('subtitle')}
      countText={countText}
      tabs={tabs}
      selectedTab={filter}
      onSelectTab={handleSelectTab}
      tabHref={tabHref}
      sidebarTitle={t('sidebar.title')}
      isEmptyDashboard={isEmptyDashboard}
      emptyDashboard={{ title: t('empty.title'), message: t('empty.message') }}
      emptyDashboardCtaText={t('empty.action')}
      emptyDashboardCtaTo="/products"
      emptyTab={{ title: t('empty.title'), message: t('empty.message') }}
      isGrouped={isGrouped}
      rows={rows}
      rowTitle={(slug) => t(`rows.${slug}`)}
      rowEmptyText={t('rows.empty')}
      showGroupedPagination={showGroupedPagination}
      content={content}
      isContentEmpty={!contentLoading && content.length === 0}
      renderCard={renderRentCard}
      links={data?.links}
      totalCount={data?.totalCount}
      currentPage={page}
      onNavigatePage={handleNavigatePage}
    />
  );
}
