// MonthlyBarChart — ad-hoc SVG bar chart, S-F1.9 (`04 V3 §5`, `05 §S-F1.9`).
// NOT in the shared component catalog — mirrors the JSP's inline `<svg class="stats-chart">`
// loop over `viewsLast12Months`/`revenueLast12Months`
// (`webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp`) 1:1: fixed 30px
// bars every 40px, 180px chart height, baseline + month-abbreviation x-axis labels.
// One component parametrized for both variants (views/revenue) per `04 V3 §5`.
// Owns its own empty state (`isEmpty`), same convention as `RentStatusDoughnut`/
// `CalendarHeatmap`. Every value (bar height %, month label, tooltip text) arrives
// pre-resolved from the caller — no `useTranslation`/number formatting in here.
import { P } from './P';

const BAR_WIDTH = 30;
const CHART_HEIGHT = 180;
const BAR_STEP = 40;
const BAR_START_X = 5;
const LABEL_OFFSET_Y = 15;

export interface MonthlyBarChartPoint {
  /** Resolved month abbreviation, e.g. "Ene" (x-axis label). */
  monthLabel: string;
  barHeightPercent: number;
  /** Fully composed tooltip text, e.g. "Ene 2026: 12" or "Ene 2026: US$ 250.00". */
  tooltip: string;
}

export interface MonthlyBarChartProps {
  /** Exactly 12 points, oldest to newest (mirrors `viewsLast12Months`/`revenueLast12Months`). */
  points: MonthlyBarChartPoint[];
  /** Accessible name for the `<svg role="img">`. */
  title: string;
  isEmpty: boolean;
  /** Bootstrap Icon class for the empty state (e.g. "bi-bar-chart-line", "bi-currency-dollar"). */
  emptyIcon: string;
  emptyLabel: string;
}

/** Monthly SVG bar chart (`.stats-chart`): 12 bars with a native tooltip per bar when `!isEmpty`, an icon+message empty state otherwise. */
export function MonthlyBarChart({ points, title, isEmpty, emptyIcon, emptyLabel }: MonthlyBarChartProps) {
  if (isEmpty) {
    return (
      <div className="surface-card surface-card--empty p-4 text-center">
        <i className={`bi ${emptyIcon} stats-empty__icon`} aria-hidden="true" />
        <P text={emptyLabel} variant="meta" className="mb-0" />
      </div>
    );
  }

  return (
    <div className="surface-card p-3">
      <svg
        className="stats-chart"
        viewBox="0 0 480 220"
        preserveAspectRatio="xMidYMid meet"
        role="img"
        aria-label={title}
      >
        <line className="stats-chart__baseline" x1={0} y1={CHART_HEIGHT} x2={480} y2={CHART_HEIGHT} />
        {points.map((point, idx) => {
          const x = idx * BAR_STEP + BAR_START_X;
          const barHeight = (point.barHeightPercent * CHART_HEIGHT) / 100;
          const y = CHART_HEIGHT - barHeight;
          return (
            <g key={idx}>
              <rect
                className="stats-bar"
                x={x}
                y={y}
                width={BAR_WIDTH}
                height={barHeight}
                tabIndex={0}
                aria-label={point.tooltip}
              >
                {/* Native tooltip on hover/focus — same `<title>` child pattern as `RentStatusDoughnut`'s
                    per-slice `<circle>` (SVG has no `title` DOM attribute in the React type defs; the
                    accessible/hoverable equivalent is a `<title>` child element). */}
                <title>{point.tooltip}</title>
              </rect>
              <text x={x + BAR_WIDTH / 2} y={CHART_HEIGHT + LABEL_OFFSET_Y} textAnchor="middle">
                {point.monthLabel}
              </text>
            </g>
          );
        })}
      </svg>
    </div>
  );
}
