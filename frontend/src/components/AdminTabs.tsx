// AdminTabs — port §3 (`ola 0`). Adaptado del port
// (`.design-sync/rts-react/src/components/AdminTabs.tsx`) con el delta D-b
// (`_ANEXO-reconciliacion-port.md §2`): los 5 links fijos pasan de `<a href>` a
// `<Link to>` de React Router (navegación interna); `tabHref` se conserva como
// override opcional pero ahora resuelve la ruta real `/admin/{tab}` por default en
// vez de quedar `undefined`. `active` sigue siendo una PROP explícita, no derivada de
// `useLocation()` — asimetría deliberada respecto de `Navbar` (S-F0.9/FX-14 del
// anexo), NO "arreglar": el caller (la pantalla admin) sabe qué tab está activo.
//
// D-a: los defaults de texto en español (labels, aria-labels) se mantienen como
// fallback de prop — las pantallas pasan `t('admin.tab.*')`, el componente no llama
// `useTranslation`.
//
// NotificationDot (componente separado del port, ola 1) todavía no existe en
// `frontend/src/components/` — para no crear un archivo fuera de esta tarea, el
// punto rojo se inlinea acá con el mismo markup/clases (`notification-dot`,
// `notification-dot--tab`, `role="status"`) que produce esa pieza para
// `variant="tab"`. Cuando `NotificationDot.tsx` exista, se puede reemplazar este
// helper local por el import sin cambiar el DOM resultante.
import { Link } from 'react-router-dom';
import { cx } from '../lib/cx';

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
  /** Builds each tab's route (default: `/admin/{tab}`). Override only for tests/special cases. */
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

const defaultTabHref = (tab: AdminTab): string => `/admin/${tab}`;

/** Inline equivalent of NotificationDot's `variant="tab"` output — see file header. */
function TabNotificationDot({ show, ariaLabel }: { show?: boolean; ariaLabel: string }) {
  if (!show) {
    return null;
  }
  return (
    <span className="notification-dot notification-dot--tab" role="status" aria-label={ariaLabel} />
  );
}

/** Admin section tab nav: 5 fixed icon+label links with notification dots on Reports/Locations when there is pending work. */
export function AdminTabs({
  active,
  pendingReports,
  pendingLocations,
  tabHref = defaultTabHref,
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
          <TabNotificationDot show={pendingReports} ariaLabel={reportsDotAriaLabel} />
        </span>
      );
    }
    if (tab === 'locations') {
      return (
        <span className="icon-with-dot">
          {icon}
          <TabNotificationDot show={pendingLocations} ariaLabel={locationsDotAriaLabel} />
        </span>
      );
    }
    return icon;
  };

  return (
    <nav className="admin-tabs" aria-label={ariaLabel}>
      {TAB_ORDER.map((tab) => (
        <Link
          key={tab}
          className={cx('admin-tabs__link', active === tab && 'admin-tabs__link--active')}
          to={tabHref(tab)}
        >
          {renderIcon(tab)}
          <span>{labels?.[tab] ?? DEFAULT_LABELS[tab]}</span>
        </Link>
      ))}
    </nav>
  );
}
