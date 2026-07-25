// RentStatusDoughnut — ad-hoc SVG chart, S-F1.9 (`04 V3 §5`, `05 §S-F1.9`).
// NOT in the shared component catalog (`03 §4`) — mirrors the JSP's inline
// `<svg class="doughnut-svg">` (`webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp`)
// 1:1: viewBox, one <circle> per slice with stroke-dasharray/offset already
// computed server-side (`models/ProductStatistics.java`), a per-slice <title> for
// screen readers, and a legend list. Owns its own empty state (`total === 0`),
// same convention as `MonthlyBarChart`/`CalendarHeatmap` (04 §5: "3 secciones
// tienen estado vacío propio"). Slices arrive pre-translated (`label`) — this
// component does not call `useTranslation` itself, same convention as the rest of
// `components/` ("Los textos de componentes compartidos se pasan por props con t()").
import { cx } from '../lib/cx';
import { P } from './P';

export interface RentStatusDoughnutSlice {
  /** e.g. "doughnut-slice--active" — the status suffix after "--" drives the legend swatch + hover pairing (stats.css). */
  cssClass: string;
  /** Already-translated label (caller resolves the raw i18n code first — see `api/queries/statistics.ts#DoughnutSliceDto`). */
  label: string;
  count: number;
  percent: number;
  dashLength: number;
  dashGap: number;
  dashOffset: number;
}

export interface RentStatusDoughnutProps {
  slices: RentStatusDoughnutSlice[];
  total: number;
  /** Accessible name for the `<svg role="img">`. */
  title: string;
  emptyLabel: string;
}

function sliceStatus(cssClass: string): string {
  return cssClass.split('--')[1] ?? cssClass;
}

/** Rent-status doughnut (`.doughnut-card`): SVG ring + legend when `total > 0`, an icon+message empty state otherwise. */
export function RentStatusDoughnut({ slices, total, title, emptyLabel }: RentStatusDoughnutProps) {
  if (total === 0) {
    return (
      <div className="surface-card surface-card--empty p-4 text-center">
        <i className="bi bi-pie-chart stats-empty__icon" aria-hidden="true" />
        <P text={emptyLabel} variant="meta" className="mb-0" />
      </div>
    );
  }

  return (
    <div className="surface-card p-4 doughnut-card">
      <div className="doughnut-card__chart">
        <svg
          className="doughnut-svg"
          viewBox="-10 -10 120 120"
          preserveAspectRatio="xMidYMid meet"
          role="img"
          aria-label={title}
        >
          <circle className="doughnut-svg__track" cx={50} cy={50} r={40} fill="none" />
          {slices.map((slice) => {
            const status = sliceStatus(slice.cssClass);
            return (
              <circle
                key={slice.cssClass}
                cx={50}
                cy={50}
                r={40}
                fill="none"
                className={cx('doughnut-slice', slice.cssClass)}
                data-status={status}
                strokeDasharray={`${slice.dashLength} ${slice.dashGap}`}
                strokeDashoffset={slice.dashOffset}
              >
                <title>
                  {slice.label} — {slice.count} ({slice.percent.toFixed(0)}%)
                </title>
              </circle>
            );
          })}
          <text
            className="doughnut-svg__total-value"
            x={50}
            y={50}
            textAnchor="middle"
            dominantBaseline="central"
          >
            {total}
          </text>
        </svg>
      </div>

      <ul className="doughnut-legend">
        {slices.map((slice) => {
          const status = sliceStatus(slice.cssClass);
          return (
            <li
              className="doughnut-legend__item text text-meta"
              data-status={status}
              key={slice.cssClass}
            >
              <span
                className={cx('doughnut-legend__swatch', `doughnut-legend__swatch--${status}`)}
                aria-hidden="true"
              />
              <span className="doughnut-legend__label">{slice.label}</span>
              <span className="doughnut-legend__count">
                {slice.count} ({slice.percent.toFixed(2)}%)
              </span>
            </li>
          );
        })}
      </ul>
    </div>
  );
}
