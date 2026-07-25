import { useRef, useState } from 'react';
import type { PointerEvent as ReactPointerEvent, ReactNode } from 'react';
import { cx } from '../lib/cx';

type Field = 'hour' | 'minute' | 'period';
type Period = 'AM' | 'PM';

interface TwState {
  /** 12h hour, 1-12. */
  h: number;
  /** Minute, 0-59. */
  m: number;
  p: Period;
}

/** Pixels of vertical pointer travel per step (same as DRAG_PX in time-wheel.js). */
const DRAG_PX = 18;

const DEFAULT_STATE: TwState = { h: 9, m: 0, p: 'AM' };

const DEFAULT_DRAG_HOUR = 'Arrastrá para cambiar la hora';
const DEFAULT_DRAG_MINUTE = 'Arrastrá para cambiar el minuto';
const DEFAULT_DRAG_PERIOD = 'Arrastrá para cambiar AM/PM';

function pad(n: number): string {
  return String(n).padStart(2, '0');
}

function toMinutes(st: TwState): number {
  let h = st.h % 12;
  if (st.p === 'PM') h += 12;
  return h * 60 + st.m;
}

function fromMinutes(total: number): TwState {
  const t = ((total % 1440) + 1440) % 1440;
  const h24 = Math.floor(t / 60);
  const m = t % 60;
  const p: Period = h24 < 12 ? 'AM' : 'PM';
  const h12 = h24 % 12 === 0 ? 12 : h24 % 12;
  return { h: h12, m, p };
}

/** Parses "HH:mm" (24h) into 12h drum state; null for empty/invalid. */
function parseValue(v: string | undefined): TwState | null {
  if (!v) return null;
  const parts = v.split(':');
  if (parts.length < 2) return null;
  const h24 = parseInt(parts[0], 10);
  const m = parseInt(parts[1], 10);
  if (isNaN(h24) || isNaN(m)) return null;
  const p: Period = h24 < 12 ? 'AM' : 'PM';
  const h12 = h24 % 12 === 0 ? 12 : h24 % 12;
  return { h: h12, m, p };
}

/** Formats drum state back to "HH:mm" (24h). */
function formatValue(st: TwState): string {
  let h = st.h % 12;
  if (st.p === 'PM') h += 12;
  return `${pad(h)}:${pad(st.m)}`;
}

/**
 * Next value for one drum, or null when the move is not allowed:
 * hours wrap through the full 24h space (flipping AM/PM at the noon/midnight
 * boundaries), minutes clamp at 0-59 (1-minute steps, no wraparound), and the
 * period drum is a two-state toggle (AM up -> PM, PM down -> AM).
 */
function computeCandidate(s: TwState, field: Field, dir: 1 | -1): TwState | null {
  if (field === 'period') {
    if (s.p === 'AM' && dir > 0) return { h: s.h, m: s.m, p: 'PM' };
    if (s.p === 'PM' && dir < 0) return { h: s.h, m: s.m, p: 'AM' };
    return null;
  }
  if (field === 'hour') {
    const h24 = (s.h % 12) + (s.p === 'PM' ? 12 : 0);
    const newH24 = (((h24 + dir) % 24) + 24) % 24;
    const h12 = newH24 % 12 === 0 ? 12 : newH24 % 12;
    return { h: h12, m: s.m, p: newH24 < 12 ? 'AM' : 'PM' };
  }
  const nm = s.m + dir;
  if (nm < 0 || nm > 59) return null;
  return { h: s.h, m: nm, p: s.p };
}

export interface TimeWheelProps {
  /**
   * Current time as "HH:mm" (24h). `""` renders the empty ("--") state.
   * Omit entirely for an uncontrolled wheel that starts empty and reveals
   * 9:00 AM (constraint-adjusted) on first interaction.
   */
  value?: string;
  /** Fires with the new "HH:mm" (24h) value on every step / first reveal. */
  onChange?: (value: string) => void;
  /**
   * Exclusive lower bound "HH:mm" (24h): steps that would make this wheel's
   * time <= min are rejected and their ghost hints hidden. For a from/to pair
   * the parent enforces from < to by passing the "from" value here on the
   * "to" wheel — the pairing itself lives with the parent, not this component.
   */
  min?: string;
  /**
   * Exclusive upper bound "HH:mm" (24h): steps that would make this wheel's
   * time >= max are rejected. Pass the "to" value here on the "from" wheel
   * (pairing enforced by the parent, see `min`).
   */
  max?: string;
  className?: string;
  /** Tooltip on the hour drum face. */
  dragHourTitle?: string;
  /** Tooltip on the minute drum face. */
  dragMinuteTitle?: string;
  /** Tooltip on the AM/PM drum face. */
  dragPeriodTitle?: string;
  /** Extra content rendered at the end (replaced the JSP tag's hidden bound fields). */
  children?: ReactNode;
}

/**
 * Slot-machine time picker: three drums (hour : minute, AM/PM) with up/down
 * step buttons, vertical pointer-drag stepping and ghost neighbor values;
 * emits "HH:mm" 24h. from<to pairing is the parent's job via `min`/`max`.
 */
export function TimeWheel({
  value,
  onChange,
  min,
  max,
  className,
  dragHourTitle = DEFAULT_DRAG_HOUR,
  dragMinuteTitle = DEFAULT_DRAG_MINUTE,
  dragPeriodTitle = DEFAULT_DRAG_PERIOD,
  children,
}: TimeWheelProps) {
  const isControlled = value !== undefined;
  const [internal, setInternal] = useState<string>('');
  const current = isControlled ? value : internal;

  const parsed = parseValue(current);
  const hasTime = parsed != null;
  const state = parsed ?? DEFAULT_STATE;

  const minMin = min != null ? mapToMinutes(min) : null;
  const maxMin = max != null ? mapToMinutes(max) : null;

  // Latest committed state, so several synchronous steps inside one drag
  // event chain correctly even before the parent re-renders (controlled).
  const liveRef = useRef<{ state: TwState; hasTime: boolean }>({ state, hasTime });
  liveRef.current = { state, hasTime };

  const dragRef = useRef<{ field: Field; lastY: number; accum: number } | null>(null);
  const [draggingField, setDraggingField] = useState<Field | null>(null);

  // Per-drum roll animation; bumping `n` remounts the strip to restart it.
  const [anim, setAnim] = useState<Record<Field, { dir: 1 | -1; n: number } | null>>({
    hour: null,
    minute: null,
    period: null,
  });

  function mapToMinutes(v: string): number | null {
    const st = parseValue(v);
    return st != null ? toMinutes(st) : null;
  }

  function constraintOk(candidate: TwState): boolean {
    const candMin = toMinutes(candidate);
    if (minMin != null && candMin <= minMin) return false;
    if (maxMin != null && candMin >= maxMin) return false;
    return true;
  }

  // First value for an empty wheel: nudge the default so it already satisfies
  // the min/max constraint (otherwise every subsequent step is rejected and
  // the wheel feels frozen — same rationale as seedState in time-wheel.js).
  function seedState(): TwState {
    let seed = liveRef.current.state;
    if (maxMin != null && toMinutes(seed) >= maxMin) seed = fromMinutes(Math.max(0, maxMin - 60));
    if (minMin != null && toMinutes(seed) <= minMin) seed = fromMinutes(Math.min(1439, minMin + 60));
    return seed;
  }

  function commit(st: TwState): void {
    liveRef.current = { state: st, hasTime: true };
    const v = formatValue(st);
    if (!isControlled) setInternal(v);
    onChange?.(v);
  }

  function animateDrum(field: Field, dir: 1 | -1): void {
    setAnim((prev) => ({ ...prev, [field]: { dir, n: (prev[field]?.n ?? 0) + 1 } }));
  }

  function step(field: Field, dir: 1 | -1): void {
    // First interaction on an empty wheel just reveals a value at a
    // constraint-valid seed; subsequent steps move it from there.
    if (!liveRef.current.hasTime) {
      commit(seedState());
      return;
    }
    const cand = computeCandidate(liveRef.current.state, field, dir);
    if (!cand) return;
    if (!constraintOk(cand)) return;
    commit(cand);
    animateDrum(field, dir);
    if (field === 'hour') animateDrum('period', dir);
  }

  function onFacePointerDown(field: Field, e: ReactPointerEvent<HTMLDivElement>): void {
    e.preventDefault();
    e.currentTarget.setPointerCapture(e.pointerId);
    dragRef.current = { field, lastY: e.clientY, accum: 0 };
    setDraggingField(field);
  }

  function onFacePointerMove(field: Field, e: ReactPointerEvent<HTMLDivElement>): void {
    const drag = dragRef.current;
    if (!drag || drag.field !== field) return;
    const dy = e.clientY - drag.lastY;
    drag.lastY = e.clientY;
    drag.accum += dy;
    while (drag.accum >= DRAG_PX) {
      step(field, -1);
      drag.accum -= DRAG_PX;
    }
    while (drag.accum <= -DRAG_PX) {
      step(field, 1);
      drag.accum += DRAG_PX;
    }
  }

  function onFacePointerEnd(): void {
    dragRef.current = null;
    setDraggingField(null);
  }

  function ghostText(field: Field, dir: 1 | -1): string {
    if (!hasTime) return '';
    const cand = computeCandidate(state, field, dir);
    if (!cand || !constraintOk(cand)) return '';
    if (field === 'period') return cand.p;
    return field === 'minute' ? pad(cand.m) : String(cand.h);
  }

  function valText(field: Field): string {
    if (!hasTime) return '--';
    if (field === 'period') return state.p;
    return field === 'minute' ? pad(state.m) : String(state.h);
  }

  function renderDrum(field: Field, title: string) {
    const a = anim[field];
    return (
      <div className={cx('profile-tw-drum', field === 'period' && 'profile-tw-drum--period')}>
        <button
          type="button"
          className="profile-tw-drum__btn profile-tw-drum__btn--up"
          tabIndex={-1}
          aria-hidden="true"
          onClick={() => step(field, 1)}
        >
          <i className="bi bi-chevron-up" />
        </button>
        <div
          className={cx('profile-tw-drum__face', draggingField === field && 'is-dragging')}
          title={title}
          onPointerDown={(e) => onFacePointerDown(field, e)}
          onPointerMove={(e) => onFacePointerMove(field, e)}
          onPointerUp={onFacePointerEnd}
          onPointerCancel={onFacePointerEnd}
        >
          <div
            key={a?.n ?? 0}
            className={cx(
              'profile-tw-drum__strip',
              a != null && (a.dir > 0 ? 'anim-up' : 'anim-down'),
            )}
          >
            <span className="profile-tw-drum__ghost">{ghostText(field, -1)}</span>
            <span className={cx('profile-tw-drum__val', !hasTime && 'profile-tw-drum__val--null')}>
              {valText(field)}
            </span>
            <span className="profile-tw-drum__ghost">{ghostText(field, 1)}</span>
          </div>
        </div>
        <button
          type="button"
          className="profile-tw-drum__btn profile-tw-drum__btn--down"
          tabIndex={-1}
          aria-hidden="true"
          onClick={() => step(field, -1)}
        >
          <i className="bi bi-chevron-down" />
        </button>
      </div>
    );
  }

  return (
    <div className={cx('profile-time-wheel', 'tw-editing', className)}>
      {renderDrum('hour', dragHourTitle)}
      <span className="profile-time-wheel__separator">:</span>
      {renderDrum('minute', dragMinuteTitle)}
      {renderDrum('period', dragPeriodTitle)}
      {children}
    </div>
  );
}
