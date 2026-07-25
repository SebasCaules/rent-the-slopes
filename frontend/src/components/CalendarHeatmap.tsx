// CalendarHeatmap — ad-hoc component, S-F1.9 (`04 V3 §5`, `05 §S-F1.9`). NOT in
// the shared component catalog. Mirrors the JSP's `<div class="calendar-heatmap">`
// loop over `Month.values()` (`ProductStatisticsController` always passes
// `Month.values()`, Jan-Dec in that order) 1:1: 12 fixed cells, `--active`
// modifier + check icon on months present in `monthsWithRentsThisYear`.
//
// IMPORTANT (04 §5 "Paridad no obvia"): the highlight is a MEMBERSHIP check
// against `activeMonths`, never an index comparison — the caller passes the raw
// `monthValue` (1-12) set from the DTO, and this component does the `.includes()`
// lookup per cell so a future reordering of `cells` can't silently break it.
import { cx } from '../lib/cx';

export interface CalendarHeatmapCell {
  /** 1-12 (`java.time.Month#getValue()`). */
  monthValue: number;
  /** Resolved month abbreviation, e.g. "Ene". */
  label: string;
}

export interface CalendarHeatmapProps {
  /** Always 12 cells, Jan-Dec, in that order (mirrors `Month.values()`). */
  cells: CalendarHeatmapCell[];
  /** `monthValue` (1-12) of the months that had a rent this year — checked by membership, not index. */
  activeMonths: number[];
}

/** 12-cell year heatmap (`.calendar-heatmap`): highlights months present in `activeMonths`. */
export function CalendarHeatmap({ cells, activeMonths }: CalendarHeatmapProps) {
  return (
    <div className="calendar-heatmap">
      {cells.map((cell) => {
        const active = activeMonths.includes(cell.monthValue);
        return (
          <div
            key={cell.monthValue}
            className={cx('calendar-cell', active && 'calendar-cell--active', 'text', 'text-meta')}
            title={cell.label}
            data-month-value={cell.monthValue}
          >
            <span className="calendar-cell__label">{cell.label}</span>
            {active ? <i className="bi bi-check2 calendar-cell__check" aria-hidden="true" /> : null}
          </div>
        );
      })}
    </div>
  );
}
