// Fallback de <Suspense> para el code-splitting por ruta (S-08, runbook
// `05-execution-runbook.md`). Se muestra brevemente mientras el chunk JS de
// la ruta destino baja de red — no hay datos que cargar todavía (eso lo
// maneja cada pantalla con su propio isPending de TanStack Query).
import { useTranslation } from 'react-i18next';

export function RouteFallback() {
  const { t } = useTranslation('common');

  return (
    <div className="d-flex justify-content-center align-items-center min-vh-100" role="status">
      <span className="spinner-border" aria-hidden="true" />
      <span className="visually-hidden">{t('common.loading')}</span>
    </div>
  );
}
