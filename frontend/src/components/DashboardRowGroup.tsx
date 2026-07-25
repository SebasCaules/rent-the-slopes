import type { ReactNode } from 'react';
import { cx } from '../lib/cx';

export interface DashboardRowGroupProps {
  /** Row heading, already i18n-resolved (`dashboard.${i18nPrefix}.row.${slug}` in the JSP). */
  title: string;
  /** Item count for the badge next to the title; also decides the empty-state branch. */
  count: number;
  /** Rendered when `count === 0` (mirrors `dashboard.row.empty` in the JSP). */
  emptyText: string;
  /** `<paw:rent-card>` cells; caller wraps each one in the `col-12 col-sm-6 col-xl-4 mb-4` grid column, same as the JSP. */
  children?: ReactNode;
  /** Native `<details>` initial state — the JSP always renders `open`. */
  defaultOpen?: boolean;
  className?: string;
}

/**
 * One collapsible row of the Activas/Finalizadas dashboard tabs. Markup 1:1 with
 * `dashboard/rents-list.jsp`'s `<section class="dashboard-row">` block (classes from
 * `css/tabs.css`): native `<details>`/`<summary>` — no JS needed for collapse/expand, and the
 * chevron rotation + toggle affordance are pure CSS (`.dashboard-row__details[open]
 * .dashboard-row__chevron`). Row grouping/order is computed by `lib/rentDashboard.ts`, not here —
 * this component only renders one already-bucketed row.
 */
export function DashboardRowGroup({
  title,
  count,
  emptyText,
  children,
  defaultOpen = true,
  className,
}: DashboardRowGroupProps) {
  const isEmpty = count === 0;

  return (
    <section className={cx('dashboard-row', className)}>
      <details className="dashboard-row__details" open={defaultOpen}>
        <summary>
          <header className="dashboard-row__header">
            <h2 className="dashboard-row__title">{title}</h2>
            <span className={cx('dashboard-row__count', isEmpty && 'dashboard-row__count--empty')}>
              {count}
            </span>
            <i className="bi bi-chevron-down dashboard-row__chevron" aria-hidden="true" />
          </header>
        </summary>

        {isEmpty ? <p className="dashboard-row__empty">{emptyText}</p> : <div className="row">{children}</div>}
      </details>
    </section>
  );
}
