import { AdminTabs } from 'rts-design-system';

export const ReportesPendientes = () => (
  <AdminTabs active="reports" pendingReports tabHref={() => '#'} />
);

export const Usuarios = () => <AdminTabs active="users" tabHref={() => '#'} />;
