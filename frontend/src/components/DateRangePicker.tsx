import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import type { CSSProperties, KeyboardEvent, ReactNode } from 'react';
import { createPortal } from 'react-dom';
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
import type { IsoRange, PriceSegment } from '../lib/calendarShared';

/** Selected range as ISO-8601 (YYYY-MM-DD) strings; an unset bound is `undefined`. */
export interface DateRangeValue {
  start?: string;
  end?: string;
}

/** Catalog filter sub-modes rendered by the optional `.calendar-filter` bar. */
export type CalendarFilterMode = 'exact' | 'from' | 'until' | 'range';

/**
 * i18n strings the tag resolved internally via `<spring:message>`.
 * Defaults are the app's default locale (Spanish, `messages.properties`) — screens
 * pass their own `t()`-resolved strings via `messages`.
 */
export interface DateRangePickerMessages {
  ariaLabel: string;
  prevYear: string;
  nextYear: string;
  prevMonth: string;
  nextMonth: string;
  clear: string;
  cleared: string;
  startSelected: string;
  startUpdated: string;
  rangeUnavailable: string;
  rangeSelected: string;
  legendPause: string;
  legendRented: string;
  legendBlocked: string;
  filterGroupAria: string;
  filterModeExact: string;
  filterModeFrom: string;
  filterModeUntil: string;
  filterModeRange: string;
  filterSummaryExact: string;
  filterSummaryFrom: string;
  filterSummaryUntil: string;
  filterSummaryRange: string;
  filterEmptyExact: string;
  filterEmptyFrom: string;
  filterEmptyUntil: string;
  filterEmptyRange: string;
  filterDisplayFrom: string;
  filterDisplayUntil: string;
}

const DEFAULT_MESSAGES: DateRangePickerMessages = {
  ariaLabel: 'Seleccionar rango de fechas',
  prevYear: 'Año anterior',
  nextYear: 'Año siguiente',
  prevMonth: 'Mes anterior',
  nextMonth: 'Mes siguiente',
  clear: 'Limpiar',
  cleared: 'Rango limpiado',
  startSelected: 'Fecha de inicio seleccionada',
  startUpdated: 'Fecha de inicio actualizada',
  rangeUnavailable: 'Rango no disponible. Seleccioná una nueva fecha de inicio',
  rangeSelected: 'Rango de fechas seleccionado',
  legendPause: 'Pausa',
  legendRented: 'Reservado',
  legendBlocked: 'Días bloqueados',
  filterGroupAria: 'Tipo de filtro por fecha',
  filterModeExact: 'Fecha exacta',
  filterModeFrom: 'Desde',
  filterModeUntil: 'Hasta',
  filterModeRange: 'Rango',
  filterSummaryExact: 'Solo el {0}',
  filterSummaryFrom: 'Desde el {0} hasta hoy',
  filterSummaryUntil: 'Hasta el {0}',
  filterSummaryRange: 'Del {0} al {1}',
  filterEmptyExact: 'Elegí un día exacto',
  filterEmptyFrom: 'Elegí la fecha de inicio',
  filterEmptyUntil: 'Elegí la fecha de fin',
  filterEmptyRange: 'Elegí el rango de fechas',
  filterDisplayFrom: 'Desde {0}',
  filterDisplayUntil: 'Hasta {0}',
};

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

/** dd/MM/yyyy — picker-specific display format (not shared, same as the tag). */
function formatDisplayDate(date: Date): string {
  return (
    String(date.getDate()).padStart(2, '0') +
    '/' +
    String(date.getMonth() + 1).padStart(2, '0') +
    '/' +
    String(date.getFullYear())
  );
}

function monthName(monthNames: string[], date: Date): string {
  return monthNames[date.getMonth()] || String(date.getMonth() + 1);
}

export interface DateRangePickerProps {
  id?: string;
  /** Field label above the control (default: i18n `calendar.label`). */
  label?: string;
  /** Input placeholder (default: i18n `calendar.placeholder`). */
  placeholder?: string;
  /** Earliest selectable date (ISO YYYY-MM-DD). */
  minDate?: string;
  /** Latest selectable date (ISO YYYY-MM-DD). */
  maxDate?: string;
  /** Current selection (controlled-ish: seeds/syncs internal state). */
  value?: DateRangeValue;
  /** Fired with the new ISO range on every selection change (replaces the tag's `calendar:change` event). */
  onChange?: (range: DateRangeValue) => void;
  /** Non-selectable ranges (scheduled pauses); rendered as pause/blocked overlay. */
  blockedRanges?: IsoRange[];
  /** Rented ranges: visual overlay only, unless `rentedBlocksSelection`. */
  rentedRanges?: IsoRange[];
  /** Default per-day price; presence activates the per-cell price spans. */
  defaultPrice?: number;
  /** Server-resolved special-price segments (never computed client-side). */
  specialPrices?: PriceSegment[];
  currencySymbol?: string;
  /** Allow selecting past days (default false). */
  allowPast?: boolean;
  /** Allow selecting future days (default true). */
  allowFuture?: boolean;
  /** Allow a same-day start=end selection (default false). */
  allowSameDay?: boolean;
  /** Public (non-owner) view: single neutral "blocked" overlay, never disclosing pause vs reservation. */
  genericBlocked?: boolean;
  /** Owner pauses calendar: rented ranges also block selection, not just overlay. */
  rentedBlocksSelection?: boolean;
  /** Catalog filter mode: 4 sub-modes (exact/from/until/range) + summary, single compact month. */
  filterModes?: boolean;
  /**
   * Popover escapes the normal document flow: portaled to `document.body` and
   * fixed-positioned under the input on open (see `calendar.tag`'s `_repositionPopover`),
   * so it can't be clipped by an ancestor's `overflow`/`sticky`/modal stacking context.
   * Used by the catalog filter panel and the product-detail reservation calendar (see `04`).
   * Default `false` keeps the popover in normal flow (e.g. inside a Bootstrap modal, where
   * the modal already owns its own stacking context and a portal would escape it).
   */
  floating?: boolean;
  /**
   * Fire `onChange` once on mount with the initial (possibly empty) range — replaces the
   * tag's `calendar:change` dispatch on init, for screens that derive other state from the
   * picker's starting value instead of duplicating the initial-value computation themselves.
   */
  notifyInitial?: boolean;
  className?: string;
  /** Extra class on the `<label>` (default `publish-field__label`, like the tag). */
  labelClass?: string;
  monthNames?: string[];
  dayNames?: string[];
  messages?: Partial<DateRangePickerMessages>;
}

/** Date-range picker of the design system: readonly input opening a two-month popover with blocked/rented/pause overlays, per-day prices, hover range preview and an optional 4-mode catalog filter bar. */
export function DateRangePicker({
  id,
  label = 'Rango de fechas',
  placeholder = 'Seleccionar fechas',
  minDate,
  maxDate,
  value,
  onChange,
  blockedRanges,
  rentedRanges,
  defaultPrice,
  specialPrices,
  currencySymbol,
  allowPast = false,
  allowFuture = true,
  allowSameDay = false,
  genericBlocked = false,
  rentedBlocksSelection = false,
  filterModes = false,
  floating = false,
  notifyInitial = false,
  className,
  labelClass = 'publish-field__label',
  monthNames = DEFAULT_MONTHS,
  dayNames = DEFAULT_DAYS,
  messages,
}: DateRangePickerProps) {
  const msg: DateRangePickerMessages = { ...DEFAULT_MESSAGES, ...messages };

  const rootRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const lastValueRef = useRef<DateRangeValue>({ start: value?.start, end: value?.end });

  const [open, setOpen] = useState(false);
  const [status, setStatus] = useState('');
  const [hoverDate, setHoverDate] = useState<Date | null>(null);
  const [floatPos, setFloatPos] = useState<{ top: number; left: number } | null>(null);

  const [range, setRange] = useState<{ start: Date | null; end: Date | null }>(() => {
    const s = parseIso(value?.start ?? null);
    let e = parseIso(value?.end ?? null);
    if (s && e && e.getTime() < s.getTime()) {
      e = null;
    }
    return { start: s, end: e };
  });

  // Filter mode inferred once from the initial values so a previously-applied
  // filter reopens in the right mode (same inference as the tag).
  const [filterMode, setFilterMode] = useState<CalendarFilterMode | null>(() => {
    if (!filterModes) {
      return null;
    }
    const s = parseIso(value?.start ?? null);
    const e = parseIso(value?.end ?? null);
    if (s && e && sameDay(s, e)) {
      return 'exact';
    }
    if (s && !e) {
      return 'from';
    }
    if (!s && e) {
      return 'until';
    }
    if (s && e) {
      return 'range';
    }
    return 'exact';
  });

  // First visible month: start month, else end month, else current month (same as the tag).
  const [viewDate, setViewDate] = useState<Date>(() => {
    const s = parseIso(value?.start ?? null);
    const e = parseIso(value?.end ?? null);
    const anchor = normalizeDate(s ?? e ?? new Date());
    return new Date(anchor.getFullYear(), anchor.getMonth(), 1);
  });

  const blocked = useMemo(() => toDateRanges(blockedRanges), [blockedRanges]);
  const rented = useMemo(() => toDateRanges(rentedRanges), [rentedRanges]);
  const minD = useMemo(() => parseIso(minDate ?? null), [minDate]);
  const maxD = useMemo(() => parseIso(maxDate ?? null), [maxDate]);

  const hasPricing = defaultPrice != null && !Number.isNaN(defaultPrice);
  const symbol = compactCurrencySymbol(currencySymbol);
  const today = normalizeDate(new Date());

  // ---- Controlled-ish sync: external value changes reset the selection (tag's setDates) ----
  useEffect(() => {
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
    setHoverDate(null);
    const anchor = normalizeDate(ns ?? new Date());
    setViewDate(new Date(anchor.getFullYear(), anchor.getMonth(), 1));
  }, [value?.start, value?.end]);

  // ---- Popover ----

  const closePopover = () => {
    setHoverDate(null);
    setOpen(false);
  };

  const togglePopover = () => {
    if (open) {
      closePopover();
    } else {
      setOpen(true);
    }
  };

  useEffect(() => {
    if (!open) {
      return;
    }
    const onDocumentClick = (event: MouseEvent) => {
      if (
        rootRef.current &&
        event.target instanceof Node &&
        !rootRef.current.contains(event.target)
      ) {
        closePopover();
      }
    };
    document.addEventListener('click', onDocumentClick);
    return () => document.removeEventListener('click', onDocumentClick);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open]);

  // ---- Floating popover positioning (portal to <body>, fixed under the input) ----
  // Mirrors calendar.tag's `_repositionPopover`: `top = root.bottom + 9px`, `left = root.left`,
  // recalculated on scroll/resize while open (the popover is detached from the component's own
  // DOM subtree once portaled, so it must reposition itself independently).
  useLayoutEffect(() => {
    if (!floating || !open) {
      return;
    }
    const updatePosition = () => {
      const rect = rootRef.current?.getBoundingClientRect();
      if (rect) {
        setFloatPos({ top: rect.bottom + 9, left: rect.left });
      }
    };
    updatePosition();
    window.addEventListener('scroll', updatePosition, { passive: true, capture: true });
    window.addEventListener('resize', updatePosition);
    return () => {
      window.removeEventListener('scroll', updatePosition, true);
      window.removeEventListener('resize', updatePosition);
    };
  }, [floating, open]);

  // ---- Validation ----

  const isBlockedDate = (date: Date): boolean =>
    isInRange(date, blocked) || (rentedBlocksSelection && isInRange(date, rented));

  const containsBlocked = (start: Date, end: Date): boolean =>
    rangeContainsBlocked(start, end, blocked) ||
    (rentedBlocksSelection && rangeContainsBlocked(start, end, rented));

  const isDisabled = (date: Date): boolean => {
    if (!allowPast && date.getTime() < today.getTime()) {
      return true;
    }
    if (!allowFuture && date.getTime() > today.getTime()) {
      return true;
    }
    if (minD && date.getTime() < minD.getTime()) {
      return true;
    }
    if (maxD && date.getTime() > maxD.getTime()) {
      return true;
    }
    return isBlockedDate(date);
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
    if (notifyInitial) {
      emitChange(range.start, range.end);
    }
    // Mount-only: intentionally does not react to later range changes (those already
    // flow through emitChange at the point of selection).
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const applyRange = (
    start: Date | null,
    end: Date | null,
    message: string,
    shouldClose: boolean,
  ) => {
    setRange({ start, end });
    setHoverDate(null);
    setStatus(message);
    setOpen(!shouldClose);
    emitChange(start, end);
  };

  const selectDate = (date: Date) => {
    if (isDisabled(date)) {
      return;
    }
    // Single-date filter modes: one click fully resolves the (from, to) pair.
    if (filterMode && filterMode !== 'range') {
      if (filterMode === 'exact') {
        applyRange(date, date, msg.startSelected, true);
      } else if (filterMode === 'from') {
        applyRange(date, null, msg.startSelected, true);
      } else {
        applyRange(null, date, msg.startSelected, true); // until
      }
      return;
    }
    const { start, end } = range;
    if (!start) {
      applyRange(date, null, msg.startSelected, false);
    } else if (!end) {
      if (allowSameDay && date.getTime() === start.getTime()) {
        applyRange(start, date, msg.rangeSelected, true);
      } else if (date.getTime() <= start.getTime()) {
        applyRange(date, null, msg.startUpdated, false);
      } else if (containsBlocked(start, date)) {
        applyRange(date, null, msg.rangeUnavailable, false);
      } else {
        applyRange(start, date, msg.rangeSelected, true);
      }
    } else {
      applyRange(date, null, msg.startSelected, false);
    }
  };

  const handleClear = () => {
    setRange({ start: null, end: null });
    setStatus(msg.cleared);
    emitChange(null, null);
    closePopover();
  };

  // ---- Filter-mode helpers ----

  const handleSetFilterMode = (mode: CalendarFilterMode) => {
    const { start, end } = range;
    const anchor = start ?? end;
    let nextStart = start;
    let nextEnd = end;
    if (mode === 'exact') {
      nextStart = anchor ?? null;
      nextEnd = anchor ?? null;
    } else if (mode === 'from') {
      nextStart = anchor ?? null;
      nextEnd = null;
    } else if (mode === 'until') {
      nextStart = null;
      nextEnd = anchor ?? null;
    } else if (start && end && sameDay(start, end)) {
      // range — drop a single-day anchor so the user can pick a real end
      nextEnd = null;
    }
    setFilterMode(mode);
    setRange({ start: nextStart, end: nextEnd });
    setHoverDate(null);
    emitChange(nextStart, nextEnd);
  };

  // ---- Display ----

  const displayValue = (() => {
    const { start, end } = range;
    if (filterMode) {
      if (filterMode === 'exact') {
        return start ? formatDisplayDate(start) : '';
      }
      if (filterMode === 'from') {
        return start ? msg.filterDisplayFrom.replace('{0}', formatDisplayDate(start)) : '';
      }
      if (filterMode === 'until') {
        return end ? msg.filterDisplayUntil.replace('{0}', formatDisplayDate(end)) : '';
      }
      if (start && end) {
        return formatDisplayDate(start) + ' – ' + formatDisplayDate(end);
      }
      if (start) {
        return formatDisplayDate(start) + ' – …';
      }
      return '';
    }
    if (start && end) {
      return formatDisplayDate(start) + ' - ' + formatDisplayDate(end);
    }
    if (start) {
      return formatDisplayDate(start) + ' - ...';
    }
    return '';
  })();

  const filterSummary = (() => {
    if (!filterMode) {
      return '';
    }
    const { start, end } = range;
    if (filterMode === 'exact') {
      return start
        ? msg.filterSummaryExact.replace('{0}', formatDisplayDate(start))
        : msg.filterEmptyExact;
    }
    if (filterMode === 'from') {
      return start
        ? msg.filterSummaryFrom.replace('{0}', formatDisplayDate(start))
        : msg.filterEmptyFrom;
    }
    if (filterMode === 'until') {
      return end
        ? msg.filterSummaryUntil.replace('{0}', formatDisplayDate(end))
        : msg.filterEmptyUntil;
    }
    if (start && end) {
      return msg.filterSummaryRange
        .replace('{0}', formatDisplayDate(start))
        .replace('{1}', formatDisplayDate(end));
    }
    return msg.filterEmptyRange;
  })();

  // ---- Hover preview ----

  const handleDayMouseEnter = (date: Date) => {
    if (filterMode && filterMode !== 'range') {
      return;
    }
    const { start, end } = range;
    if (!start || end) {
      return;
    }
    if (isDisabled(date) || date.getTime() <= start.getTime()) {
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

  // ---- Keyboard ----

  const handleInputKeyDown = (event: KeyboardEvent<HTMLInputElement>) => {
    if (event.key === 'Enter' || event.key === ' ' || event.key === 'ArrowDown') {
      event.preventDefault();
      setOpen(true);
    }
  };

  const handlePopoverKeyDown = (event: KeyboardEvent<HTMLDivElement>) => {
    if (event.key === 'Escape') {
      event.preventDefault();
      closePopover();
      inputRef.current?.focus();
    }
  };

  // ---- Month grid ----

  const monthCells = (monthDate: Date): ReactNode[] => {
    const cells: ReactNode[] = [];
    const firstDay = new Date(monthDate.getFullYear(), monthDate.getMonth(), 1);
    const daysInMonth = new Date(monthDate.getFullYear(), monthDate.getMonth() + 1, 0).getDate();
    const leadingEmpty = (firstDay.getDay() + 6) % 7;
    const { start, end } = range;

    let previewStart: Date | null = null;
    let previewEnd: Date | null = null;
    if (start && !end && hoverDate && hoverDate.getTime() > start.getTime()) {
      previewStart = start;
      previewEnd = hoverDate;
    }
    const activeEnd = end ?? previewEnd;
    const hasRange = !!(start && activeEnd && activeEnd.getTime() > start.getTime());

    for (let e = 0; e < leadingEmpty; e++) {
      cells.push(
        <span key={`empty-${e}`} className="calendar-picker__day--empty" aria-hidden="true" />,
      );
    }

    for (let day = 1; day <= daysInMonth; day++) {
      const date = new Date(monthDate.getFullYear(), monthDate.getMonth(), day);
      const isoDate = fmtIso(date);
      const disabled = isDisabled(date);
      const isStart = sameDay(date, start);
      const isEnd = sameDay(date, end);
      const isPvwEnd = !!(previewEnd && sameDay(date, previewEnd));

      const classes = ['calendar-picker__day'];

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

      if (sameDay(date, today)) {
        classes.push('calendar-picker__day--today');
      }

      const singleFilter = !!filterMode && filterMode !== 'range';
      if (singleFilter) {
        // exact / from / until all resolve to one highlighted anchor day, rendered as a
        // self-contained rounded pill (no in-range / preview / range-edge styling).
        const filterAnchor = start ?? end;
        if (filterAnchor && sameDay(date, filterAnchor)) {
          classes.push('calendar-picker__day--selected', 'calendar-picker__day--range-single');
        }
      } else {
        if (isStart || isEnd) {
          classes.push('calendar-picker__day--selected');
        } else if (isBetween(date, start, end)) {
          classes.push('calendar-picker__day--in-range');
        } else if (isBetween(date, previewStart, previewEnd)) {
          classes.push('calendar-picker__day--in-range-preview');
        }
        if (isPvwEnd) {
          classes.push('calendar-picker__day--hover-end');
        }
        if (isStart) {
          classes.push(
            hasRange ? 'calendar-picker__day--range-start' : 'calendar-picker__day--range-single',
          );
        }
        if ((isEnd || isPvwEnd) && hasRange) {
          classes.push('calendar-picker__day--range-end');
        }
      }

      // Blocked-day overlay. In generic (public) mode the viewer is not the owner, so we must NOT
      // disclose pause-vs-reservation: any blocked day gets a single neutral "blocked" overlay.
      // In owner mode, existing scheduled pauses win over rented (pause precedence).
      const isBlockedRange = blocked.length > 0 && isInRange(date, blocked);
      if (genericBlocked) {
        if (isBlockedRange || (rented.length > 0 && isInRange(date, rented))) {
          classes.push('calendar-picker__day--blocked-overlay');
        }
      } else if (isBlockedRange) {
        classes.push('calendar-picker__day--pause-overlay');
      } else if (rented.length > 0 && isInRange(date, rented)) {
        classes.push('calendar-picker__day--rented-overlay');
      }

      cells.push(
        <button
          key={isoDate}
          type="button"
          className={classes.join(' ')}
          disabled={disabled}
          onClick={() => selectDate(date)}
          onMouseEnter={() => handleDayMouseEnter(date)}
        >
          <span className="calendar-picker__day-number">{day}</span>
          {priceNode}
        </button>,
      );
    }
    return cells;
  };

  const weekdays = (
    <div className="calendar-picker__weekdays" aria-hidden="true">
      <span>{dayNames[0]}</span>
      <span>{dayNames[1]}</span>
      <span>{dayNames[2]}</span>
      <span>{dayNames[3]}</span>
      <span>{dayNames[4]}</span>
      <span>{dayNames[5]}</span>
      <span>{dayNames[6]}</span>
    </div>
  );

  const firstMonth = viewDate;
  const secondMonth = new Date(viewDate.getFullYear(), viewDate.getMonth() + 1, 1);

  const filterModeButtons: Array<{ mode: CalendarFilterMode; icon: string; label: string }> = [
    { mode: 'exact', icon: 'bi-calendar-event', label: msg.filterModeExact },
    { mode: 'from', icon: 'bi-arrow-right-circle', label: msg.filterModeFrom },
    { mode: 'until', icon: 'bi-arrow-left-circle', label: msg.filterModeUntil },
    { mode: 'range', icon: 'bi-calendar-range', label: msg.filterModeRange },
  ];

  // Floating popover: fixed-positioned + portaled to <body> so it escapes any ancestor's
  // overflow/sticky/modal stacking context (see calendar.css `--z-calendar-floating`).
  // Inline `display` substitutes for the `.calendar-picker--open .calendar-picker__popover`
  // CSS descendant rule, which stops applying once the node is detached into the portal.
  const popoverStyle: CSSProperties | undefined = floating
    ? {
        position: 'fixed',
        top: floatPos?.top ?? 0,
        left: floatPos?.left ?? 0,
        display: open ? 'block' : 'none',
      }
    : undefined;

  const popoverNode = (
    <div
      id={id ? `${id}-popover` : undefined}
      className={cx(
        'calendar-picker__popover surface-card',
        hasPricing && 'calendar-picker--with-prices',
        floating && 'calendar-picker__popover--floating',
      )}
      style={popoverStyle}
      role="dialog"
      aria-label={msg.ariaLabel}
      aria-hidden={!open}
      onKeyDown={handlePopoverKeyDown}
    >
      {filterModes ? (
        <div className="calendar-filter">
          <div className="calendar-filter__modes" role="group" aria-label={msg.filterGroupAria}>
            {filterModeButtons.map((entry) => (
              <button
                key={entry.mode}
                type="button"
                className={cx('calendar-filter__mode', filterMode === entry.mode && 'is-active')}
                aria-pressed={filterMode === entry.mode}
                onClick={() => handleSetFilterMode(entry.mode)}
              >
                <i className={cx('bi', entry.icon)} aria-hidden="true" />
                <span>{entry.label}</span>
              </button>
            ))}
          </div>
          <p className="calendar-filter__summary" aria-live="polite">
            {filterSummary}
          </p>
        </div>
      ) : null}

      <div className="calendar-picker__header">
        <div className="calendar-picker__year-row">
          <button
            type="button"
            className="calendar-picker__nav"
            aria-label={msg.prevYear}
            onClick={() => setViewDate((v) => new Date(v.getFullYear() - 1, v.getMonth(), 1))}
          >
            <i className="bi bi-chevron-left" />
          </button>
          <div className="calendar-picker__year">{String(viewDate.getFullYear())}</div>
          <button
            type="button"
            className="calendar-picker__nav"
            aria-label={msg.nextYear}
            onClick={() => setViewDate((v) => new Date(v.getFullYear() + 1, v.getMonth(), 1))}
          >
            <i className="bi bi-chevron-right" />
          </button>
        </div>
      </div>

      <div className="calendar-picker__months">
        <div className="calendar-picker__month-panel">
          <div className="calendar-picker__month-header">
            <button
              type="button"
              className="calendar-picker__nav"
              aria-label={msg.prevMonth}
              onClick={() => setViewDate((v) => new Date(v.getFullYear(), v.getMonth() - 1, 1))}
            >
              <i className="bi bi-chevron-left" />
            </button>
            <div className="calendar-picker__month">{monthName(monthNames, firstMonth)}</div>
            <button
              type="button"
              className="calendar-picker__nav calendar-picker__nav--single-next"
              aria-label={msg.nextMonth}
              onClick={() => setViewDate((v) => new Date(v.getFullYear(), v.getMonth() + 1, 1))}
            >
              <i className="bi bi-chevron-right" />
            </button>
          </div>
          {weekdays}
          <div className="calendar-picker__grid" role="grid" onMouseLeave={handleGridMouseLeave}>
            {monthCells(firstMonth)}
          </div>
        </div>

        <div className="calendar-picker__month-panel">
          <div className="calendar-picker__month-header">
            <div className="calendar-picker__month">{monthName(monthNames, secondMonth)}</div>
            <button
              type="button"
              className="calendar-picker__nav"
              aria-label={msg.nextMonth}
              onClick={() => setViewDate((v) => new Date(v.getFullYear(), v.getMonth() + 1, 1))}
            >
              <i className="bi bi-chevron-right" />
            </button>
          </div>
          {weekdays}
          <div className="calendar-picker__grid" role="grid" onMouseLeave={handleGridMouseLeave}>
            {monthCells(secondMonth)}
          </div>
        </div>
      </div>

      <div
        className="calendar-picker__legend"
        hidden={rented.length === 0 && blocked.length === 0}
      >
        {genericBlocked ? (
          <span className="calendar-picker__legend-item">
            <span
              className="calendar-picker__legend-swatch calendar-picker__legend-swatch--blocked"
              aria-hidden="true"
            />
            {msg.legendBlocked}
          </span>
        ) : (
          <>
            <span className="calendar-picker__legend-item">
              <span
                className="calendar-picker__legend-swatch calendar-picker__legend-swatch--rented"
                aria-hidden="true"
              />
              {msg.legendRented}
            </span>
            <span className="calendar-picker__legend-item">
              <span
                className="calendar-picker__legend-swatch calendar-picker__legend-swatch--pause"
                aria-hidden="true"
              />
              {msg.legendPause}
            </span>
          </>
        )}
      </div>

      <div className="calendar-picker__footer">
        <button type="button" className="calendar-picker__clear" onClick={handleClear}>
          {msg.clear}
        </button>
      </div>

      <p
        id={id ? `${id}-status` : undefined}
        className="calendar-picker__status visually-hidden"
        aria-live="polite"
      >
        {status}
      </p>
    </div>
  );

  return (
    <div
      ref={rootRef}
      className={cx(
        'calendar-picker',
        filterModes && 'calendar-picker--single-month',
        hasPricing && 'calendar-picker--with-prices',
        open && 'calendar-picker--open',
        className,
      )}
    >
      <label htmlFor={id} className={cx('form-label', labelClass)}>
        {label}
      </label>

      <div className="calendar-picker__control">
        <input
          ref={inputRef}
          id={id}
          type="text"
          className="form-control calendar-picker__input publish-field__control"
          placeholder={placeholder}
          readOnly
          value={displayValue}
          aria-haspopup="dialog"
          aria-expanded={open}
          aria-controls={id ? `${id}-popover` : undefined}
          onClick={togglePopover}
          onKeyDown={handleInputKeyDown}
        />
        <span className="calendar-picker__control-icon" aria-hidden="true">
          <i className="bi bi-calendar3" />
        </span>
      </div>

      {floating ? createPortal(popoverNode, document.body) : popoverNode}
    </div>
  );
}
