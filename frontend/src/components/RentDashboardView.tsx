// RentDashboardView — shared shell for `/dashboard/rents` (role=renter) and
// `/dashboard/received` (role=provider), S-10 (`0_Plans/design-sync/plan_hallazgos-app-desde-design-sync.md`).
//
// Before this extraction, `RentsDashboardPage.tsx` and `ReceivedDashboardPage.tsx` were an
// ~295-line fork of each other: identical layout (PageHeader + sticky RentTabs sidebar +
// grouped-rows-or-flat-grid content + Pagination) and an identical `outcomeLabels` lookup table
// duplicated word-for-word. This component owns ALL of that shared JSX/wiring; the two route
// files that use it stay thin — they only resolve i18n text, build the `RentTab[]`/rows/query
// hooks, and supply a `renderCard` function for their own `RentCard` prop wiring (which
// genuinely differs by role: renter passes `reviewTo`/`rentAgainTo`, provider passes
// `onAccept`/`onReject`).
//
// Generic over `T extends DashboardRent` so it works for both the renter dashboard's `RentDto`
// rows and the provider dashboard's `DashboardRow` rows (both already satisfy `DashboardRent` —
// `rentStatus` + `finished` — per `lib/rentDashboard.ts`).
import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { PageHeader } from './PageHeader';
import { EmptyState } from './EmptyState';
import { Pagination } from './Pagination';
import { RentTabs } from './RentTabs';
import type { RentTab } from './RentTabs';
import { DashboardRowGroup } from './DashboardRowGroup';
import type { DashboardRent, DashboardRowGroupData } from '../lib/rentDashboard';

export interface RentDashboardEmptyCopy {
  title: string;
  message: string;
}

export interface RentDashboardViewProps<T extends DashboardRent> {
  /** Page heading block (`PageHeader`). */
  title: string;
  subtitle: string;
  countText: string;

  /** Sticky sidebar (`RentTabs`). */
  tabs: RentTab[];
  selectedTab: string;
  onSelectTab: (slug: string) => void;
  /** Builds each tab's real href (`?filter=<slug>&...`) so right-click/middle-click/copy work (S-14). */
  tabHref: (slug: string) => string;
  sidebarTitle: string;

  /** Whole-dashboard empty state (zero rents across every tab). */
  isEmptyDashboard: boolean;
  emptyDashboard: RentDashboardEmptyCopy;
  /** CTA rendered only in the whole-dashboard empty state (`/products` for renter, `/publish` for provider). */
  emptyDashboardCtaText?: string;
  emptyDashboardCtaTo?: string;

  /** Per-tab empty state (flat, non-grouped tab with zero matches — no CTA). */
  emptyTab: RentDashboardEmptyCopy;

  /** Grouped tabs (Activas/Finalizadas) render `DashboardRowGroup` rows instead of a flat grid. */
  isGrouped: boolean;
  rows: DashboardRowGroupData<T>[];
  rowTitle: (slug: string) => string;
  rowEmptyText: string;
  /** Whether the grouped branch shows a pager (only "Finalizadas" does — "Activas" never paginates). */
  showGroupedPagination: boolean;

  /** Flat grid (Caducadas/Rechazadas). */
  content: readonly T[];
  isContentEmpty: boolean;

  /** Renders one already-wrapped `<RentCard>` grid cell (key included) for either layout. */
  renderCard: (item: T) => ReactNode;

  /** Pagination (shared by both the grouped-and-paginated branch and the flat grid). */
  links?: Record<string, string>;
  totalCount?: number;
  currentPage: number;
  onNavigatePage: (url: string) => void;
}

/**
 * Shared shell for the renter/provider rent dashboards: header, sticky status-tabs sidebar, and
 * either grouped rows or a flat paginated grid, depending on the selected tab. Callers own all
 * i18n resolution, data fetching, and `RentCard` prop wiring — this component only lays out the
 * already-resolved pieces.
 */
export function RentDashboardView<T extends DashboardRent>({
  title,
  subtitle,
  countText,
  tabs,
  selectedTab,
  onSelectTab,
  tabHref,
  sidebarTitle,
  isEmptyDashboard,
  emptyDashboard,
  emptyDashboardCtaText,
  emptyDashboardCtaTo,
  emptyTab,
  isGrouped,
  rows,
  rowTitle,
  rowEmptyText,
  showGroupedPagination,
  content,
  isContentEmpty,
  renderCard,
  links,
  totalCount,
  currentPage,
  onNavigatePage,
}: RentDashboardViewProps<T>) {
  const { t: tCommon } = useTranslation('common');

  const pagination = links ? (
    <Pagination
      links={links}
      totalCount={totalCount}
      currentPage={currentPage}
      onNavigate={onNavigatePage}
      navAriaLabel={tCommon('pagination.nav.aria')}
      prevAriaLabel={tCommon('pagination.prev.aria')}
      nextAriaLabel={tCommon('pagination.next.aria')}
    />
  ) : null;

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={title} subtitle={subtitle} countText={countText} />

        <div className="row g-4 align-items-start">
          <div className="col-12 col-lg-3">
            <RentTabs
              tabs={tabs}
              selectedTab={selectedTab}
              onSelect={onSelectTab}
              tabHref={tabHref}
              title={sidebarTitle}
            />
          </div>

          <div className="col-12 col-lg-9 dashboard-results">
            {isEmptyDashboard ? (
              <EmptyState
                icon="bi-inbox"
                title={emptyDashboard.title}
                description={emptyDashboard.message}
                ctaText={emptyDashboardCtaText}
                ctaTo={emptyDashboardCtaTo}
              />
            ) : isGrouped ? (
              <>
                <div className="dashboard-rows">
                  {rows.map((row) => (
                    <DashboardRowGroup
                      key={row.slug}
                      title={rowTitle(row.slug)}
                      count={row.items.length}
                      emptyText={rowEmptyText}
                    >
                      {row.items.map((item) => renderCard(item))}
                    </DashboardRowGroup>
                  ))}
                </div>

                {showGroupedPagination ? pagination : null}
              </>
            ) : isContentEmpty ? (
              <EmptyState icon="bi-inbox" title={emptyTab.title} description={emptyTab.message} />
            ) : (
              <>
                <div className="row">{content.map((item) => renderCard(item))}</div>

                {pagination}
              </>
            )}
          </div>
        </div>
      </div>
    </section>
  );
}
