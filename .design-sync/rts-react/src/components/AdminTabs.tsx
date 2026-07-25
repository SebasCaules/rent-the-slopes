import { cx } from '../lib/cx';
import { NotificationDot } from './NotificationDot';

export type AdminTab = 'users' | 'products' | 'reports' | 'actions' | 'locations';

const DEFAULT_LABELS: Record<AdminTab, string> = {
  users: 'Usuarios',
  products: 'Productos',
  reports: 'Reportes',
  actions: 'Acciones',
  locations: 'Ubicaciones',
};

const TAB_ICON: Record<AdminTab, string> = {
  users: 'bi-people',
  products: 'bi-box-seam',
  reports: 'bi-flag',
  actions: 'bi-clock-history',
  locations: 'bi-geo-alt',
};

const TAB_ORDER: AdminTab[] = ['users', 'products', 'reports', 'actions', 'locations'];

export interface AdminTabsProps {
  /** Which of the 5 fixed links is highlighted. */
  active: AdminTab;
  /** Shows the red notification dot on the Reports tab (pending reports counter). */
  pendingReports?: boolean;
  /** Shows the red notification dot on the Locations tab (pending locations counter). */
  pendingLocations?: boolean;
  /** Builds each tab's href (the app links to /admin/{tab}); links render without href when omitted. */
  tabHref?: (tab: AdminTab) => string;
  /** Per-tab label overrides; defaults are the Spanish i18n values (admin.tab.*). */
  labels?: Partial<Record<AdminTab, string>>;
  /** aria-label of the nav; default = i18n `admin.tabs.aria`. */
  ariaLabel?: string;
  /** aria-label of the reports dot; default = i18n `admin.tabs.notification.reports`. */
  reportsDotAriaLabel?: string;
  /** aria-label of the locations dot; default = i18n `admin.tabs.notification.locations`. */
  locationsDotAriaLabel?: string;
}

/** Admin section tab nav: 5 fixed icon+label links with notification dots on Reports/Locations when there is pending work. */
export function AdminTabs({
  active,
  pendingReports,
  pendingLocations,
  tabHref,
  labels,
  ariaLabel = 'Secciones de administración',
  reportsDotAriaLabel = 'Hay reportes pendientes de revisión',
  locationsDotAriaLabel = 'Hay ubicaciones pendientes de aprobación',
}: AdminTabsProps) {
  const renderIcon = (tab: AdminTab) => {
    const icon = <i className={cx('bi', TAB_ICON[tab])} aria-hidden="true" />;
    if (tab === 'reports') {
      return (
        <span className="icon-with-dot">
          {icon}
          <NotificationDot show={pendingReports} ariaLabel={reportsDotAriaLabel} variant="tab" />
        </span>
      );
    }
    if (tab === 'locations') {
      return (
        <span className="icon-with-dot">
          {icon}
          <NotificationDot show={pendingLocations} ariaLabel={locationsDotAriaLabel} variant="tab" />
        </span>
      );
    }
    return icon;
  };

  return (
    <nav className="admin-tabs" aria-label={ariaLabel}>
      {TAB_ORDER.map((tab) => (
        <a
          key={tab}
          className={cx('admin-tabs__link', active === tab && 'admin-tabs__link--active')}
          href={tabHref?.(tab)}
        >
          {renderIcon(tab)}
          <span>{labels?.[tab] ?? DEFAULT_LABELS[tab]}</span>
        </a>
      ))}
    </nav>
  );
}
