// StatCard — port §3 (ola 1). Adaptado del port (`.design-sync/rts-react/src/components/StatCard.tsx`)
// sin cambios: no tiene props de link ni assets propios. `explanation` sigue usando el atributo nativo
// `title` como tooltip (sin JS de Bootstrap) — `data-bs-toggle` se conserva solo porque el CSS lo
// selecciona (cursor: help + outline en foco), no dispara ningún comportamiento de Bootstrap.
import { cx } from '../lib/cx';

export interface StatCardProps {
  /** Metric label under the value. */
  label: string;
  /** Metric value (preformatted string, or a number — see `numeric`). */
  value: string | number;
  /** Bootstrap Icon class (e.g. "bi-eye") rendered above the value. */
  icon?: string;
  /** Small helper text under the label. */
  hint?: string;
  /** When set, the card becomes focusable and shows this text as a native tooltip. */
  explanation?: string;
  /** Format `value` with locale digit grouping (the JSP's fmt:formatNumber). */
  numeric?: boolean;
}

/** Statistic card (`.stat-card`): optional icon, big value, label and hint; with `explanation` it gains a native tooltip and help cursor. */
export function StatCard({ label, value, icon, hint, explanation, numeric }: StatCardProps) {
  const displayValue = numeric ? Number(value).toLocaleString() : value;
  const hasExplanation = Boolean(explanation);

  return (
    <div
      className="stat-card"
      tabIndex={hasExplanation ? 0 : undefined}
      // Kept because the CSS selects on it (cursor: help + focus-visible outline); no Bootstrap JS involved.
      data-bs-toggle={hasExplanation ? 'tooltip' : undefined}
      title={explanation || undefined}
    >
      {icon ? (
        <div className="stat-card__icon">
          <i className={cx('bi', icon)} />
        </div>
      ) : null}
      <div className="stat-card__value text text-h3">{displayValue}</div>
      <div className="stat-card__label text text-meta">{label}</div>
      {hint ? <div className="stat-card__hint text text-meta">{hint}</div> : null}
    </div>
  );
}
