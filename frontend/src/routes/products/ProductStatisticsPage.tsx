// ProductStatisticsPage — `/products/:id/statistics`, S-F1.9 (`04 V3 §5`, `05 §S-F1.9`).
//
// Guard: owner-self on the backend (`@productAccessHandler.isOwner`, same rule as
// the legacy `ProductStatisticsController.productStats` `@PreAuthorize`) — a
// non-owner request 403s. There is no client-side ownership pre-check (role/
// ownership guards are UX-only, `04 §1.6`: the backend is the only source of
// truth) — this component just renders whatever `errorPageProps`/`<ErrorPage/>`
// (`api/client.ts`) maps a 403/404/etc response to, same wiring as
// `components/ErrorPage.integration.test.tsx`. A malformed `:id` (non-numeric)
// short-circuits to a 404 before ever calling the API, mirroring
// `MethodArgumentTypeMismatchException` -> 404 on the old MVC controller.
//
// Read-only screen: no forms, no mutations, no state-in-URL (`04 V3 §5`).
//
// Charts are ad-hoc SVG components (`components/RentStatusDoughnut`,
// `components/MonthlyBarChart`, `components/CalendarHeatmap`) — NOT in the shared
// component catalog (`03 §4`), they mirror the JSP's inline SVG 1:1
// (`webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp`). Every chart
// value (dash lengths/percents/bar heights) is precomputed server-side
// (`models/ProductStatistics.java` does all the math in its constructor) — this
// page only resolves i18n and formats numbers, it never recomputes chart geometry.
//
// `rentStatusSlices[].label` is a RAW i18n message code from the backend (e.g.
// "productStats.doughnut.active"), not translated text — resolved here with
// `t(slice.label)` against the literal `productStats.doughnut.*` keys mirrored in
// this namespace's JSON (D-14, `04 V3 §5`). `null` values (`conversionRate`,
// `averageRentDurationDays`, `averageRating`) render the `empty.value` placeholder
// ("—"), never `0`/`NaN`.
import { useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { ErrorPage } from '../../components/ErrorPage';
import { PageHeader } from '../../components/PageHeader';
import { H2 } from '../../components/H2';
import { StatCard } from '../../components/StatCard';
import { RentStatusDoughnut } from '../../components/RentStatusDoughnut';
import type { RentStatusDoughnutSlice } from '../../components/RentStatusDoughnut';
import { MonthlyBarChart } from '../../components/MonthlyBarChart';
import type { MonthlyBarChartPoint } from '../../components/MonthlyBarChart';
import { CalendarHeatmap } from '../../components/CalendarHeatmap';
import type { CalendarHeatmapCell } from '../../components/CalendarHeatmap';
import { errorPageProps } from '../../api/client';
import {
  formatFixed2,
  formatGrouped2,
  formatPercent,
  useProductStatistics,
} from '../../api/queries/statistics';
import type { MonthlyValueDto } from '../../api/queries/statistics';
import { CURRENCY_SLUG } from '../../lib/domain';
import { useDocumentTitle } from '../useDocumentTitle';

const MONTH_VALUES: readonly number[] = [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12];

export function ProductStatisticsPage() {
  useDocumentTitle('productStatistics.title');
  const { t } = useTranslation('statistics');
  const { id } = useParams<{ id: string }>();
  const productId = id != null && id !== '' ? Number(id) : NaN;
  const validId = Number.isFinite(productId);

  const { data: stats, isLoading, isError, error } = useProductStatistics(validId ? productId : null);

  if (!validId) {
    return <ErrorPage code={404} />;
  }

  if (isLoading) {
    return (
      <section className="section-secondary">
        <div className="container">
          <p>{t('loading')}</p>
        </div>
      </section>
    );
  }

  if (isError) {
    return <ErrorPage {...(errorPageProps(error) ?? { code: 500 })} />;
  }

  if (!stats) {
    return <ErrorPage code={404} />;
  }

  const emptyVal = t('empty.value');
  const currencySymbol = t(`currency.symbol.${CURRENCY_SLUG[stats.currency]}`);

  const monthAbbrev = (monthValue: number): string => t(`month.abbrev.${monthValue}`);
  const monthLabel = (mv: MonthlyValueDto): string => `${monthAbbrev(mv.month.monthValue)} ${mv.month.year}`;

  const viewsPoints: MonthlyBarChartPoint[] = stats.viewsLast12Months.map((mv) => ({
    monthLabel: monthAbbrev(mv.month.monthValue),
    barHeightPercent: mv.barHeightPercent,
    tooltip: t('chart.tooltip.month', { month: monthLabel(mv), value: mv.value }),
  }));

  const revenuePoints: MonthlyBarChartPoint[] = stats.revenueLast12Months.map((mv) => ({
    monthLabel: monthAbbrev(mv.month.monthValue),
    barHeightPercent: mv.barHeightPercent,
    tooltip: t('chart.tooltip.month', {
      month: monthLabel(mv),
      value: `${currencySymbol} ${formatFixed2(mv.value)}`,
    }),
  }));

  const doughnutSlices: RentStatusDoughnutSlice[] = stats.rentStatusSlices.map((slice) => ({
    cssClass: slice.cssClass,
    label: t(slice.label),
    count: slice.count,
    percent: slice.percent,
    dashLength: slice.dashLength,
    dashGap: slice.dashGap,
    dashOffset: slice.dashOffset,
  }));

  const heatmapCells: CalendarHeatmapCell[] = MONTH_VALUES.map((monthValue) => ({
    monthValue,
    label: monthAbbrev(monthValue),
  }));

  const conversionDisplay = stats.conversionRate != null ? formatPercent(stats.conversionRate) : emptyVal;
  const avgDurationDisplay =
    stats.averageRentDurationDays != null ? stats.averageRentDurationDays.toFixed(2) : emptyVal;
  const avgRatingDisplay = stats.averageRating != null ? stats.averageRating.toFixed(2) : emptyVal;

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader
          title={t('title')}
          subtitle={t('subtitle', { productTitle: stats.productTitle })}
          backHref={`/products/${stats.productId}`}
          backText={t('back.toProduct')}
          className="stats-hero stats-hero--animate"
          titleClassName="stats-hero__title mb-2"
          subtitleClassName="text text-subtitle"
        />

        {/* Big-number cards */}
        <section className="stats-section stats-reveal">
          <div className="row g-3 stats-cards-grid">
            <div className="col-6 col-md-3">
              <StatCard
                label={t('card.totalRents.label')}
                value={stats.approvedRents}
                numeric
                icon="bi-bag-check"
                explanation={t('card.totalRents.explain')}
              />
            </div>
            <div className="col-6 col-md-3">
              <StatCard
                label={t('card.revenue.label')}
                value={`${currencySymbol} ${formatGrouped2(stats.totalRevenue)}`}
                icon="bi-currency-dollar"
                explanation={t('card.revenue.explain')}
              />
            </div>
            <div className="col-6 col-md-3">
              <StatCard
                label={t('card.totalViews.label')}
                value={stats.totalViews}
                numeric
                icon="bi-eye"
                explanation={t('card.totalViews.explain')}
              />
            </div>
            <div className="col-6 col-md-3">
              <StatCard
                label={t('card.identifiedViewers.label')}
                value={stats.identifiedViewers}
                numeric
                icon="bi-person-check"
                explanation={t('card.identifiedViewers.explain')}
              />
            </div>
            <div className="col-6 col-md-3">
              <StatCard
                label={t('card.conversion.label')}
                value={conversionDisplay}
                icon="bi-graph-up"
                explanation={t('card.conversion.explain')}
              />
            </div>
            <div className="col-6 col-md-3">
              <StatCard
                label={t('card.avgDuration.label')}
                value={avgDurationDisplay}
                icon="bi-calendar-range"
                explanation={t('card.avgDuration.explain')}
              />
            </div>
            <div className="col-6 col-md-3">
              <StatCard
                label={t('card.reviewCount.label')}
                value={stats.reviewCount}
                numeric
                icon="bi-chat-square-text"
                explanation={t('card.reviewCount.explain')}
              />
            </div>
          </div>
        </section>

        {/* Rent status doughnut */}
        <section className="stats-section stats-reveal">
          <H2 text={t('chart.rentStatus')} className="mb-3" />
          <RentStatusDoughnut
            slices={doughnutSlices}
            total={stats.totalRents}
            title={t('chart.rentStatus')}
            emptyLabel={t('noData')}
          />
        </section>

        {/* Monthly charts (views + revenue, side-by-side on >= lg) */}
        <div className="row g-3 stats-section stats-reveal">
          <div className="col-12 col-lg-6">
            <H2 text={t('chart.viewsByMonth')} className="mb-3" />
            <MonthlyBarChart
              points={viewsPoints}
              title={t('chart.viewsByMonth')}
              isEmpty={stats.totalViews === 0}
              emptyIcon="bi-bar-chart-line"
              emptyLabel={t('noData')}
            />
          </div>
          <div className="col-12 col-lg-6">
            <H2 text={t('chart.revenueByMonth')} className="mb-3" />
            <MonthlyBarChart
              points={revenuePoints}
              title={t('chart.revenueByMonth')}
              isEmpty={stats.totalRevenue === 0}
              emptyIcon="bi-currency-dollar"
              emptyLabel={t('noData')}
            />
          </div>
        </div>

        {/* Calendar heatmap */}
        <section className="stats-section stats-reveal">
          <H2 text={t('heatmap.title')} className="mb-3" />
          <CalendarHeatmap cells={heatmapCells} activeMonths={stats.monthsWithRentsThisYear} />
        </section>

        {/* Reviews & loyalty footer */}
        <section className="stats-section stats-reveal">
          <H2 text={t('section.reviews')} className="mb-3" />
          <div className="row g-3 stats-cards-grid">
            <div className="col-6 col-md-4">
              <StatCard
                label={t('card.avgRating.label')}
                value={avgRatingDisplay}
                icon="bi-star-fill"
                explanation={t('card.avgRating.explain')}
              />
            </div>
            <div className="col-6 col-md-4">
              <StatCard
                label={t('card.reviewCount.label')}
                value={stats.reviewCount}
                numeric
                icon="bi-chat-square-text"
                explanation={t('card.reviewCount.explain')}
              />
            </div>
            <div className="col-6 col-md-4">
              <StatCard
                label={t('card.repeatRenters.label')}
                value={stats.repeatRenters}
                numeric
                icon="bi-arrow-repeat"
                explanation={t('card.repeatRenters.explain')}
              />
            </div>
          </div>
        </section>
      </div>
    </section>
  );
}
