import { useEffect, useMemo, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { cx } from '../lib/cx';
import {
  compactCurrencySymbol,
  fmtIso,
  formatPriceLabel,
  isBetween,
  isInRange,
  normalizeDate,
  parseIso,
  priceForDate,
  rangeContainsBlocked,
  sameDay,
  toDateRanges,
} from '../lib/calendarShared';
import type { DateRange, IsoRange, PriceSegment } from '../lib/calendarShared';
import type { DateRangeValue } from './DateRangePicker';

/** Rented range as ISO strings; `renter` is the tag's optional per-range renter name. */
export interface RentedRange extends IsoRange {
  renter?: string;
}

const DEFAULT_MONTHS = [
  'Enero',
  'Febrero',
  'Marzo',
  'Abril',
  'Mayo',
  'Junio',
  'Julio',
  'Agosto',
  'Septiembre',
  'Octubre',
  'Noviembre',
  'Diciembre',
];

const DEFAULT_DAYS = ['Lun', 'Mar', 'Mie', 'Jue', 'Vie', 'Sab', 'Dom'];

export interface AvailabilityCalendarProps {
  id?: string;
  /**
   * Rendering mode, mirroring the tag's "presence of startName" switch:
   * `readonly` (default) — provider availability view: non-clickable `<div>` cells with
   * rented/paused overlays and a 3-state legend. `interactive` — booking view: `<button>`
   * cells with range selection + hover preview, no legend.
   */
  mode?: 'readonly' | 'interactive';
  /** Rented periods; overlay in both modes (readonly legend calls it "Alquilado"). */
  rentedRanges?: RentedRange[];
  /** Paused periods; overlay in both modes. */
  pausedRanges?: IsoRange[];
  /** Interactive mode only: ranges that cannot be selected. */
  blockedRanges?: IsoRange[];
  /** Interactive mode only: earliest selectable date (ISO YYYY-MM-DD). */
  minDate?: string;
  /** Interactive mode only: current selection (controlled-ish, seeds/syncs internal state). */
  value?: DateRangeValue;
  /** Interactive mode only: fired with the new ISO range on every selection change (replaces the tag's `calendar:change` event). */
  onChange?: (range: DateRangeValue) => void;
  /** Fired after prev/next navigation (replaces the tag's `availcal:monthchange` event; month is 0-based). */
  onMonthChange?: (year: number, month: number) => void;
  /**
   * Interactive mode only: fire `onChange` once on mount with the initial (possibly empty)
   * range — replaces the tag's `calendar:change` dispatch on init, for screens that derive
   * other state from the picker's starting value instead of duplicating that computation.
   */
  notifyInitial?: boolean;
  /** Default per-day price; presence activates per-cell price spans. */
  defaultPrice?: number;
  /** Server-resolved special-price segments (never computed client-side). */
  specialPrices?: PriceSegment[];
  currencySymbol?: string;
  className?: string;
  monthNames?: string[];
  dayNames?: string[];
  prevMonthLabel?: string;
  nextMonthLabel?: string;
  legendAvailableLabel?: string;
  legendRentedLabel?: string;
  legendPausedLabel?: string;
}

/** Single-month availability calendar: read-only provider view (rented/paused overlays + 3-state legend) or interactive booking view (range selection with hover preview), per the `mode` prop. */
export function AvailabilityCalendar({
  id,
  mode = 'readonly',
  rentedRanges,
  pausedRanges,
  blockedRanges,
  minDate,
  value,
  onChange,
  onMonthChange,
  notifyInitial = false,
  defaultPrice,
  specialPrices,
  currencySymbol,
  className,
  monthNames = DEFAULT_MONTHS,
  dayNames = DEFAULT_DAYS,
  prevMonthLabel = 'Mes anterior',
  nextMonthLabel = 'Mes siguiente',
  legendAvailableLabel = 'Disponible',
  legendRentedLabel = 'Alquilado',
  legendPausedLabel = 'Pausado por el proveedor',
}: AvailabilityCalendarProps) {
  const interactive = mode === 'interactive';

  const rented = useMemo(() => toDateRanges(rentedRanges), [rentedRanges]);
  const paused = useMemo(() => toDateRanges(pausedRanges), [pausedRanges]);
  const blocked = useMemo<DateRange[]>(
    () => (interactive ? toDateRanges(blockedRanges) : []),
    [interactive, blockedRanges],
  );
  const minD = useMemo(
    () => (interactive ? parseIso(minDate ?? null) : null),
    [interactive, minDate],
  );

  const hasPricing = defaultPrice != null && !Number.isNaN(defaultPrice);
  const symbol = compactCurrencySymbol(currencySymbol);
  const today = normalizeDate(new Date());

  // Visible month always starts at the current month, like the tag (even when a
  // selection is seeded — only an external value *change* jumps to its start month).
  const [view, setView] = useState<{ year: number; month: number }>(() => {
    const now = new Date();
    return { year: now.getFullYear(), month: now.getMonth() };
  });

  const [range, setRange] = useState<{ start: Date | null; end: Date | null }>(() => ({
    start: interactive ? parseIso(value?.start ?? null) : null,
    end: interactive ? parseIso(value?.end ?? null) : null,
  }));
  const [hoverDate, setHoverDate] = useState<Date | null>(null);
  const lastValueRef = useRef<DateRangeValue>({ start: value?.start, end: value?.end });

  // ---- Controlled-ish sync: external value changes reset the selection (tag's setDates) ----
  useEffect(() => {
    if (!interactive) {
      return;
    }
    const s = value?.start;
    const e = value?.end;
    if (lastValueRef.current.start === s && lastValueRef.current.end === e) {
      return;
    }
    lastValueRef.current = { start: s, end: e };
    const ns = parseIso(s ?? null);
    let ne = parseIso(e ?? null);
    if (ns && ne && ne.getTime() < ns.getTime()) {
      ne = null;
    }
    setRange({ start: ns, end: ne });
    if (ns) {
      setView({ year: ns.getFullYear(), month: ns.getMonth() });
    }
    setHoverDate(null);
  }, [interactive, value?.start, value?.end]);

  // ---- Validation (interactive mode) ----

  const isDisabledDate = (date: Date): boolean => {
    if (!interactive) {
      return false;
    }
    if (date.getTime() < today.getTime()) {
      return true;
    }
    if (minD && date.getTime() < minD.getTime()) {
      return true;
    }
    return isInRange(date, blocked);
  };

  // ---- Selection ----

  const emitChange = (start: Date | null, end: Date | null) => {
    const next: DateRangeValue = {
      start: start ? fmtIso(start) : undefined,
      end: end ? fmtIso(end) : undefined,
    };
    lastValueRef.current = next;
    onChange?.(next);
  };

  // ---- Notify-on-mount: replaces the tag's `calendar:change` dispatch at init time ----
  useEffect(() => {
    if (interactive && notifyInitial) {
      emitChange(range.start, range.end);
    }
    // Mount-only: intentionally does not react to later range changes (those already
    // flow through emitChange at the point of selection).
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const selectDate = (date: Date) => {
    if (!interactive || isDisabledDate(date)) {
      return;
    }
    const { start, end } = range;
    let nextStart: Date | null;
    let nextEnd: Date | null;
    if (!start) {
      nextStart = date;
      nextEnd = null;
    } else if (!end) {
      if (date.getTime() <= start.getTime()) {
        nextStart = date;
        nextEnd = null;
      } else if (rangeContainsBlocked(start, date, blocked)) {
        nextStart = date;
        nextEnd = null;
      } else {
        nextStart = start;
        nextEnd = date;
      }
    } else {
      nextStart = date;
      nextEnd = null;
    }
    setRange({ start: nextStart, end: nextEnd });
    setHoverDate(null);
    emitChange(nextStart, nextEnd);
  };

  // ---- Hover preview (interactive mode) ----

  const handleDayMouseEnter = (date: Date) => {
    const { start, end } = range;
    if (!interactive || !start || end) {
      return;
    }
    if (isDisabledDate(date) || date.getTime() <= start.getTime()) {
      if (hoverDate) {
        setHoverDate(null);
      }
      return;
    }
    if (!hoverDate || hoverDate.getTime() !== date.getTime()) {
      setHoverDate(date);
    }
  };

  const handleGridMouseLeave = () => {
    if (hoverDate && !range.end) {
      setHoverDate(null);
    }
  };

  // ---- Navigation ----

  const goPrev = () => {
    const next =
      view.month === 0
        ? { year: view.year - 1, month: 11 }
        : { year: view.year, month: view.month - 1 };
    setView(next);
    onMonthChange?.(next.year, next.month);
  };

  const goNext = () => {
    const next =
      view.month === 11
        ? { year: view.year + 1, month: 0 }
        : { year: view.year, month: view.month + 1 };
    setView(next);
    onMonthChange?.(next.year, next.month);
  };

  // ---- Month grid ----

  const cells: ReactNode[] = [];
  {
    const { year, month } = view;
    const { start, end } = range;
    const firstDay = new Date(year, month, 1);
    const daysInMonth = new Date(year, month + 1, 0).getDate();
    const leadingDays = (firstDay.getDay() + 6) % 7;

    // Hover-preview range (interactive only)
    let previewStart: Date | null = null;
    let previewEnd: Date | null = null;
    if (interactive && start && !end && hoverDate && hoverDate.getTime() > start.getTime()) {
      previewStart = start;
      previewEnd = hoverDate;
    }
    const activeEnd = interactive ? (end ?? previewEnd) : null;
    const hasRange = !!(interactive && start && activeEnd && activeEnd.getTime() > start.getTime());

    // Leading empty cells (readonly mode leaves them class-less, like the tag)
    for (let e = 0; e < leadingDays; e++) {
      cells.push(
        <span
          key={`empty-${e}`}
          aria-hidden="true"
          className={interactive ? 'calendar-picker__day--empty' : undefined}
        />,
      );
    }

    for (let day = 1; day <= daysInMonth; day++) {
      const date = new Date(year, month, day);
      const isoDate = fmtIso(date);

      // Rented / paused overlay with connected-pill classes (both modes)
      const overlayClasses: string[] = [];
      const prevDate = new Date(year, month, day - 1);
      const nextDate = new Date(year, month, day + 1);
      const dayOfWeek = (date.getDay() + 6) % 7; // 0=Mon 6=Sun
      if (isInRange(date, rented)) {
        overlayClasses.push('avail-calendar__day--rented');
        const prevRented = day > 1 && isInRange(prevDate, rented);
        const nextRented = day < daysInMonth && isInRange(nextDate, rented);
        if (!prevRented || dayOfWeek === 0) {
          overlayClasses.push('avail-calendar__day--range-start');
        }
        if (!nextRented || dayOfWeek === 6) {
          overlayClasses.push('avail-calendar__day--range-end');
        }
      } else if (isInRange(date, paused)) {
        overlayClasses.push('avail-calendar__day--paused');
        const prevPaused = day > 1 && isInRange(prevDate, paused);
        const nextPaused = day < daysInMonth && isInRange(nextDate, paused);
        if (!prevPaused || dayOfWeek === 0) {
          overlayClasses.push('avail-calendar__day--range-start');
        }
        if (!nextPaused || dayOfWeek === 6) {
          overlayClasses.push('avail-calendar__day--range-end');
        }
      }

      if (interactive) {
        // --- Interactive (booking) cell — reuses calendar.css .calendar-picker__day styles ---
        const disabled = isDisabledDate(date);
        const classes = ['calendar-picker__day'];

        const isStart = sameDay(date, start);
        const isEnd = sameDay(date, end);
        const isPreviewEnd = !!(previewEnd && sameDay(date, previewEnd));

        if (isStart || isEnd) {
          classes.push('calendar-picker__day--selected');
        } else if (isBetween(date, start, end)) {
          classes.push('calendar-picker__day--in-range');
        } else if (isBetween(date, previewStart, previewEnd)) {
          classes.push('calendar-picker__day--in-range-preview');
        }
        if (isStart) {
          classes.push(
            hasRange ? 'calendar-picker__day--range-start' : 'calendar-picker__day--range-single',
          );
        }
        if ((isEnd || isPreviewEnd) && hasRange) {
          classes.push('calendar-picker__day--range-end');
        }
        if (isPreviewEnd) {
          classes.push('calendar-picker__day--hover-end');
        }

        let priceNode: ReactNode = null;
        if (hasPricing && !disabled) {
          const amount = priceForDate(isoDate, specialPrices ?? [], defaultPrice ?? null);
          if (amount !== null && !Number.isNaN(amount) && amount > 0) {
            classes.push('calendar-picker__day--has-price');
            priceNode = (
              <span className="calendar-picker__day-price">
                {symbol ? <span className="calendar-picker__day-currency">{symbol}</span> : null}
                {formatPriceLabel(amount)}
              </span>
            );
          }
        }

        cells.push(
          <button
            key={isoDate}
            type="button"
            className={[...classes, ...overlayClasses].join(' ')}
            disabled={disabled}
            onClick={() => selectDate(date)}
            onMouseEnter={() => handleDayMouseEnter(date)}
          >
            <span className="calendar-picker__day-number">{day}</span>
            {priceNode}
          </button>,
        );
      } else {
        // --- Read-only (provider availability) cell ---
        const classes = ['avail-calendar__day-cell', ...overlayClasses];
        if (date.getTime() < today.getTime()) {
          classes.push('avail-calendar__day--past');
        }

        let priceNode: ReactNode = null;
        if (hasPricing) {
          const amount = priceForDate(isoDate, specialPrices ?? [], defaultPrice ?? null);
          if (amount !== null && !Number.isNaN(amount) && amount > 0) {
            classes.push('calendar-picker__day--has-price');
            priceNode = (
              <span className="calendar-picker__day-price">
                {symbol ? <span className="calendar-picker__day-currency">{symbol}</span> : null}
                {formatPriceLabel(amount)}
              </span>
            );
          }
        }

        cells.push(
          <div key={isoDate} className={classes.join(' ')} role="gridcell" aria-label={isoDate}>
            <span className="calendar-picker__day-number">{day}</span>
            {priceNode}
          </div>,
        );
      }
    }
  }

  const monthLabel = (monthNames[view.month] || String(view.month + 1)) + ' ' + view.year;

  return (
    <div
      id={id}
      className={cx('avail-calendar', hasPricing && 'calendar-picker--with-prices', className)}
    >
      <div className="avail-calendar__header d-flex align-items-center justify-content-between mb-2">
        <button
          type="button"
          className="btn btn-sm btn-outline-secondary avail-calendar__prev"
          aria-label={prevMonthLabel}
          onClick={goPrev}
        >
          <i className="bi bi-chevron-left" />
        </button>
        <span className="avail-calendar__month-label fw-semibold">{monthLabel}</span>
        <button
          type="button"
          className="btn btn-sm btn-outline-secondary avail-calendar__next"
          aria-label={nextMonthLabel}
          onClick={goNext}
        >
          <i className="bi bi-chevron-right" />
        </button>
      </div>

      <div className="avail-calendar__weekdays d-grid text-center mb-1" aria-hidden="true">
        <span>{dayNames[0]}</span>
        <span>{dayNames[1]}</span>
        <span>{dayNames[2]}</span>
        <span>{dayNames[3]}</span>
        <span>{dayNames[4]}</span>
        <span>{dayNames[5]}</span>
        <span>{dayNames[6]}</span>
      </div>

      {/* Single month grid. calendar-picker__grid brings its gap CSS. */}
      <div
        className="avail-calendar__grid calendar-picker__grid d-grid"
        role="grid"
        onMouseLeave={interactive ? handleGridMouseLeave : undefined}
      >
        {cells}
      </div>

      {/* Legend — read-only mode only; interactive mode has no rented/paused overlay */}
      {!interactive ? (
        <div className="avail-calendar__legend d-flex flex-wrap gap-3 mt-3">
          <span>
            <span className="avail-calendar__swatch avail-calendar__swatch--available me-1" />
            {legendAvailableLabel}
          </span>
          <span>
            <span className="avail-calendar__swatch avail-calendar__swatch--rented me-1" />
            {legendRentedLabel}
          </span>
          <span>
            <span className="avail-calendar__swatch avail-calendar__swatch--paused me-1" />
            {legendPausedLabel}
          </span>
        </div>
      ) : null}
    </div>
  );
}
