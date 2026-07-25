// ReceivedDashboardPage — `/dashboard/received` (role=provider), S-F2.2 (`04 V4 §2`,
// `05 §S-F2.2`).
//
// Guard: USER autenticado — sin `@PreAuthorize` de ownership adicional (`role=provider` en la
// query ya acota a `loggedUser.id` como proveedor, mismo criterio que la pantalla renter).
//
// Espejo de `/dashboard/rents` (rol renter) con las 3 diferencias documentadas en `04 V4 §2`:
// - Subtítulo + CTA de "sin reservas en absoluto" contextual por rol: "Publicar" → `/publish`
//   (nunca "Ver catálogo").
// - Namespace de filas `dashboard.received.row.*` (no `dashboard.rents.row.*`).
// - Ningún `RentCard` de esta vista muestra el CTA de reseña (`role="provider"` ya lo bloquea en
//   el propio componente — nunca se le pasa `canReview` a este DTO, ver `receivedDashboard.ts`).
//
// Estado-en-URL: `filter` (cambiar de tab resetea `receivedPage` a 1) + `receivedPage` — nombre
// de param PROPIO de esta pantalla (no colisiona con la paginación de otra vista en la misma
// URL, `docs/pagination-and-search.md` "Multiple paginations on one page"). "Activas" no pagina
// (agrupa todo lo que devuelve `page=1` — "suele caber", mismo criterio que el JSP legacy);
// "Finalizadas"/"Caducadas"/"Rechazadas" sí.
//
// Acciones de provider en las cards: SIEMPRE navegan a `/rents/{id}` (`05 §S-F2.2`: "responder →
// /rents/:id") — el estado-máquina real (aceptar/rechazar/revisar pago/confirmar devolución) es
// responsabilidad de `RentManagePage` (S-F2.3), nunca una mutación inline desde el dashboard.
import { useEffect, useMemo, useState } from 'react';
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { EmptyState } from '../../components/EmptyState';
import { Pagination } from '../../components/Pagination';
import { RentTabs } from '../../components/RentTabs';
import type { RentTab } from '../../components/RentTabs';
import { RentCard } from '../../components/RentCard';
import type { RentCardData } from '../../components/RentCard';
import { DashboardRowGroup } from '../../components/DashboardRowGroup';
import { useToast } from '../../components/ToastProvider';
import { useDocumentTitle } from '../useDocumentTitle';
import { useCatalogLocations } from '../../api/queries/catalog';
import type { CatalogLocationOption } from '../../api/queries/catalog';
import {
  RECEIVED_DASHBOARD_FILTER_SLUGS,
  receivedDashboardFilterFromSlugOrDefault,
  useReceivedDashboardPage,
  useReceivedDashboardTabCounts,
} from '../../api/queries/receivedDashboard';
import type { ReceivedRentDto } from '../../api/queries/receivedDashboard';
import { groupActiveRents, groupFinishedRents } from '../../lib/rentDashboard';
import type { DashboardRent } from '../../lib/rentDashboard';
import { CURRENCY_SLUG, RENT_STATUS_SLUG } from '../../lib/domain';
import type { RentStatus } from '../../lib/domain';

// `rentCard.outcome.*` statuses (`RentCard`'s `outcomeLabels`) — every status except the 4
// ACTIVE ones, which never show a banner. Same SSOT list (`RENT_STATUS_SLUG`) and the same
// "array of statuses -> generated key" pattern as `RentsDashboardPage.OUTCOME_STATUSES`, so
// adding a new terminal `RentStatus` only means adding one line here (not hand-writing a new
// nine-line object entry) and the `Record<RentStatus, ...>` typing below still forces every
// status to resolve a key.
const OUTCOME_STATUSES: RentStatus[] = [
  'PAYMENT_ACCEPTED',
  'EXPIRED',
  'PAYMENT_ACCEPTANCE_EXPIRED',
  'REJECTED',
  'CANCELLED',
  'PAYMENT_CANCELLED',
  'RETURN_PENDING',
  'RETURNED',
  'RETURN_LATE',
];

/** Resolves a raw `Location` code to its city name, same private helper as `HistoryPage.tsx`/`CatalogPage.tsx` (not shared — each screen keeps its own tiny copy). */
function locationLabel(rawLocation: string, locations: CatalogLocationOption[]): string {
  const match = locations.find(
    (location) => location.slug.toUpperCase() === rawLocation || location.city.toUpperCase() === rawLocation,
  );
  return match ? match.city : rawLocation;
}

/** `dd/MM/yyyy` from a bare `YYYY-MM-DD` string, parsed as plain text (never through `Date`) so no timezone shift can move the day — same fixed pattern as `pawfn:fmtDate`. */
function formatIsoDate(iso: string): string {
  const [y, m, d] = iso.split('-');
  return `${d}/${m}/${y}`;
}

interface DashboardRow extends DashboardRent {
  rentId: number;
  card: RentCardData;
}

function toRow(rent: ReceivedRentDto, locations: CatalogLocationOption[], t: (key: string) => string): DashboardRow {
  return {
    rentId: rent.rentId,
    rentStatus: rent.rentStatus,
    finished: rent.finished,
    card: {
      productTitle: rent.productTitle,
      imageUrls: rent.productImageIds.map((id) => `/api/images/${id}`),
      periodFromText: formatIsoDate(rent.rentFrom),
      periodToText: formatIsoDate(rent.rentTo),
      otherPartyName: rent.otherUser,
      totalAmount: rent.priceAtRentTime,
      currencySymbol: t(`currencySymbol.${CURRENCY_SLUG[rent.currency]}`),
      status: rent.rentStatus,
      finished: rent.finished,
      location: locationLabel(rent.location, locations),
      // `canReview` never set — this view never shows the review CTA (see module doc).
    },
  };
}

export function ReceivedDashboardPage() {
  useDocumentTitle('dashboardReceived.title');
  const { t } = useTranslation('dashboardReceived');
  const { t: tCommon } = useTranslation('common');
  const { t: tProductCard } = useTranslation('productCard');
  const { show: showToast } = useToast();
  const navigate = useNavigate();
  const location = useLocation();

  const [searchParams, setSearchParams] = useSearchParams();
  const filter = receivedDashboardFilterFromSlugOrDefault(searchParams.get('filter'));
  const isActivas = filter === 'activas';
  const isFinalizadas = filter === 'finalizadas';
  const isGrouped = isActivas || isFinalizadas;
  const requestedPage = Math.max(1, Number.parseInt(searchParams.get('receivedPage') ?? '1', 10) || 1);
  const contentPage = isActivas ? 1 : requestedPage;

  const { data, isLoading: isContentLoading } = useReceivedDashboardPage(filter, contentPage);
  const tabCounts = useReceivedDashboardTabCounts();
  const { data: locations = [] } = useCatalogLocations();

  // `rentCard.outcome.*` per status x role, generated from `OUTCOME_STATUSES` — mirrors
  // `RentsDashboardPage`'s `outcomeLabels` `useMemo`, resolved through this screen's own
  // `dashboardReceived` namespace (`rentCard.outcome.<slug>.<role>`) instead of the shared
  // `rentCard` namespace.
  const outcomeLabels = useMemo(
    () =>
      Object.fromEntries(
        OUTCOME_STATUSES.map((status) => [
          status,
          {
            renter: t(`rentCard.outcome.${RENT_STATUS_SLUG[status]}.renter`),
            provider: t(`rentCard.outcome.${RENT_STATUS_SLUG[status]}.provider`),
          },
        ]),
      ) as Partial<Record<RentStatus, Record<'renter' | 'provider', string>>>,
    [t],
  );

  // Consumida una sola vez desde `location.state` (lazy `useState`, mismo patrón que
  // `LoginPage.tsx`) — la deja `RentManagePage` (S-F2.3) al volver acá tras un `PATCH
  // /rents/:id` fallido con 409 (`04 V4 §1` "rentStateError flash").
  const [hadStateError] = useState<boolean>(
    () => Boolean((location.state as { rentStateError?: boolean } | null)?.rentStateError),
  );
  useEffect(() => {
    if (hadStateError) {
      showToast(t('flash.stateError'), 'error');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [hadStateError]);

  function handleFilterSelect(slug: string): void {
    const next = new URLSearchParams(searchParams);
    next.set('filter', slug);
    next.set('receivedPage', '1');
    setSearchParams(next);
  }

  function handleNavigatePage(url: string): void {
    const target = new URL(url, window.location.origin);
    const targetPage = target.searchParams.get('page');
    const next = new URLSearchParams(searchParams);
    if (targetPage) {
      next.set('receivedPage', targetPage);
    }
    setSearchParams(next);
  }

  const content = data?.content ?? [];
  const rows = content.map((rent) => toRow(rent, locations, t));
  const groupedRows = isActivas ? groupActiveRents(rows) : isFinalizadas ? groupFinishedRents(rows) : [];

  const isLoading = isContentLoading || tabCounts.isLoading;
  const hasAnyRents = tabCounts.totalCount > 0;
  const countText = t('counter', { shown: content.length, count: tabCounts.totalCount });

  const tabList: RentTab[] = RECEIVED_DASHBOARD_FILTER_SLUGS.map((slug) => ({
    slug,
    label: t(`tab.${slug}`),
    count: tabCounts.counts[slug] ?? 0,
  }));

  function renderCard(row: DashboardRow) {
    return (
      <div className="col-12 col-sm-6 col-xl-4 mb-4" key={row.rentId}>
        <RentCard
          rent={row.card}
          role="provider"
          to={`/rents/${row.rentId}`}
          onAccept={() => navigate(`/rents/${row.rentId}`)}
          onReject={() => navigate(`/rents/${row.rentId}`)}
          periodFromText={t('rentCard.from')}
          periodToText={t('rentCard.to')}
          rentedByText={t('rentCard.rentedBy')}
          ownerText={t('rentCard.owner')}
          rejectText={t('rentCard.reject')}
          acceptText={t('rentCard.accept')}
          bookAgainText={t('rentCard.bookAgain')}
          menuAriaText={t('rentCard.menuAria')}
          ctaUploadPaymentText={t('rentCard.cta.uploadPayment')}
          ctaReviewPaymentText={t('rentCard.cta.reviewPayment')}
          ctaLeaveReviewText={t('rentCard.cta.leaveReview')}
          ctaConfirmReturnText={t('rentCard.cta.confirmReturn')}
          infoAwaitingResponseText={t('rentCard.info.awaitingResponse')}
          infoAwaitingPaymentText={t('rentCard.info.awaitingPayment')}
          infoAwaitingApprovalText={t('rentCard.info.awaitingApproval')}
          infoPaymentInReviewText={t('rentCard.info.paymentInReview')}
          infoIconAriaText={t('rentCard.info.iconAria')}
          prevText={tProductCard('prev')}
          nextText={tProductCard('next')}
          confirmedUpcomingText={t('rentCard.outcome.confirmed-upcoming.provider')}
          outcomeLabels={outcomeLabels}
        />
      </div>
    );
  }

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} countText={countText} />

        <div className="row g-4 align-items-start">
          <div className="col-12 col-lg-3">
            <RentTabs tabs={tabList} selectedTab={filter} onSelect={handleFilterSelect} title={t('sidebarTitle')} />
          </div>

          <div className="col-12 col-lg-9 dashboard-results">
            {!isLoading && !hasAnyRents ? (
              <EmptyState
                icon="bi-inbox"
                title={t('empty.title')}
                description={t('empty.message')}
                ctaText={t('empty.cta')}
                ctaTo="/publish"
              />
            ) : isGrouped ? (
              <>
                <div className="dashboard-rows">
                  {groupedRows.map((row) => (
                    <DashboardRowGroup
                      key={row.slug}
                      title={t(`row.${row.slug}`)}
                      count={row.items.length}
                      emptyText={t('row.empty')}
                    >
                      {row.items.map((item) => renderCard(item))}
                    </DashboardRowGroup>
                  ))}
                </div>

                {isFinalizadas && data ? (
                  <Pagination
                    links={data.links}
                    totalCount={data.totalCount}
                    currentPage={contentPage}
                    onNavigate={handleNavigatePage}
                    navAriaLabel={tCommon('pagination.nav.aria')}
                    prevAriaLabel={tCommon('pagination.prev.aria')}
                    nextAriaLabel={tCommon('pagination.next.aria')}
                  />
                ) : null}
              </>
            ) : !isLoading && content.length === 0 ? (
              <EmptyState icon="bi-inbox" title={t('empty.title')} description={t('empty.message')} />
            ) : (
              <>
                <div className="row">{rows.map((row) => renderCard(row))}</div>

                {data ? (
                  <Pagination
                    links={data.links}
                    totalCount={data.totalCount}
                    currentPage={contentPage}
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
      </div>
    </section>
  );
}
