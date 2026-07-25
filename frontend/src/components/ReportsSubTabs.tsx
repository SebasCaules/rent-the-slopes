// ReportsSubTabs — NUEVO (`_ANEXO-reconciliacion-port.md §4`: no existe en el port,
// `admin/reports.jsp` lo tenía como markup inline — un `<nav class="admin-tabs
// admin-tabs--inner">` con 2 links fijos, "Dashboard" y "Repetidos"). Espeja el patrón ya
// establecido por `AdminTabs.tsx` (mismas clases `admin-tabs__link`/`--active`, mismo estilo
// de props): `active` es una PROP explícita (no derivada de `useLocation()` — misma asimetría
// deliberada FX-14 que `AdminTabs`, el caller sabe qué sub-tab está activo), los 2 links usan
// `<Link>` de React Router (D-b) y los labels mantienen su default en español como fallback
// (D-a) — las pantallas pasan `t('admin.reports.tab.*')`.
//
// Reusado por S-F3.1 (`/admin/reports`) y S-F3.2 (`/admin/reports/repeated`).
import { Link } from 'react-router-dom';
import { cx } from '../lib/cx';

export type ReportsSubTab = 'dashboard' | 'repeated';

const DEFAULT_LABELS: Record<ReportsSubTab, string> = {
  dashboard: 'Dashboard',
  repeated: 'Repetidos',
};

const TAB_ICON: Record<ReportsSubTab, string> = {
  dashboard: 'bi-list-ul',
  repeated: 'bi-bar-chart',
};

const TAB_ORDER: ReportsSubTab[] = ['dashboard', 'repeated'];

const defaultTabHref = (tab: ReportsSubTab): string =>
  tab === 'dashboard' ? '/admin/reports' : '/admin/reports/repeated';

export interface ReportsSubTabsProps {
  /** Which of the 2 fixed links is highlighted. */
  active: ReportsSubTab;
  /** Builds each tab's route (default: `/admin/reports` / `/admin/reports/repeated`). Override only for tests. */
  tabHref?: (tab: ReportsSubTab) => string;
  /** Per-tab label overrides; defaults are the Spanish i18n values (`admin.reports.tab.*`). */
  labels?: Partial<Record<ReportsSubTab, string>>;
  /** aria-label of the nav; default = i18n `admin.reports.subTabs.aria`. */
  ariaLabel?: string;
  className?: string;
}

/** Inner nav for the reports section: "Dashboard" (list + filters) vs "Repetidos" (repeat offenders). */
export function ReportsSubTabs({
  active,
  tabHref = defaultTabHref,
  labels,
  ariaLabel = 'Secciones de reportes',
  className,
}: ReportsSubTabsProps) {
  return (
    <nav className={cx('admin-tabs', 'admin-tabs--inner', className)} aria-label={ariaLabel}>
      {TAB_ORDER.map((tab) => (
        <Link
          key={tab}
          className={cx('admin-tabs__link', active === tab && 'admin-tabs__link--active')}
          to={tabHref(tab)}
        >
          <i className={cx('bi', TAB_ICON[tab])} aria-hidden="true" />
          <span>{labels?.[tab] ?? DEFAULT_LABELS[tab]}</span>
        </Link>
      ))}
    </nav>
  );
}
