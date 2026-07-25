// FilterPanel — port §3 (ola 1). Adaptado del port (`.design-sync/rts-react/src/components/FilterPanel.tsx`)
// sin cambios: no expone props de link (D-b no aplica) ni maneja estado propio. `title` mantiene su
// default en español ("Filtros") como fallback — las pantallas pasan `t(...)`.
import type { ReactNode } from 'react';
import { cx } from '../lib/cx';

export interface FilterPanelProps {
  /** Panel heading (defaults to the app's "Filtros"). */
  title?: string;
  /** Adds `filter-panel--sticky` so the panel sticks while the results scroll. */
  sticky?: boolean;
  className?: string;
  /** Panel content — typically a stack of FilterSection. */
  children?: ReactNode;
}

/** Sidebar filter panel over `.card.filter-panel.surface-card`: 3-line filter icon + title header and a body slot for filter sections. */
export function FilterPanel({ title = 'Filtros', sticky, className, children }: FilterPanelProps) {
  return (
    <aside
      className={cx('card filter-panel surface-card', sticky && 'filter-panel--sticky', className)}
    >
      <div className="card-body filter-panel__inner">
        <div className="filter-panel__header">
          <span className="filter-panel__icon" aria-hidden="true">
            <svg
              viewBox="0 0 24 24"
              width="18"
              height="18"
              fill="none"
              xmlns="http://www.w3.org/2000/svg"
              role="img"
              focusable="false"
            >
              <path d="M4 7H20" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
              <circle cx="9" cy="7" r="1.7" fill="currentColor" />
              <path d="M4 12H20" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
              <circle cx="15" cy="12" r="1.7" fill="currentColor" />
              <path d="M4 17H20" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
              <circle cx="11.5" cy="17" r="1.7" fill="currentColor" />
            </svg>
          </span>
          <h2 className="filter-panel__title">{title}</h2>
        </div>

        <div className="filter-panel__body">{children}</div>
      </div>
    </aside>
  );
}
