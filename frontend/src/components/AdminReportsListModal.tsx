// AdminReportsListModal — port §3 (`ola 3`, S-F3.0). Adaptado del port
// (`.design-sync/rts-react/src/components/AdminReportsListModal.tsx`) con el delta estándar
// (`_ANEXO-reconciliacion-port.md §2`):
//
// - D-a (i18n): `closeLabel`/`emptyLabel` mantienen su default en español como fallback — las
//   pantallas pasan `t('admin.reports.repeated.modal.*')`. `title`/`subtitle` no tienen default
//   (siempre provistos por el caller, mismo contrato que el port).
// - D-b (links): `reportHref` pasa a `reportTo` — construye el `to` interno (`/admin/reports/{id}`)
//   que `AdminReportItem` resuelve con `<Link>`.
// - Fix (S-F3.3 review): las 5 props de labels de `AdminReportItem`
//   (`productLabel`/`reporterLabel`/`reasonRowLabel`/`commentsLabel`/`viewDetailLabel`) no se
//   reenviaban acá — cada `AdminReportItem` renderizado dentro del modal caía siempre en sus
//   defaults hardcodeados en español, sin importar el locale activo del caller. Ahora el modal
//   las acepta y las reenvía tal cual a cada card (mismo patrón que `showProductColumn`).
//
// Sin portal ni foco atrapado (mismo patrón ya establecido en `ConfirmModal`/`FeedbackModal` de
// este proyecto): `open=false` no renderiza nada; `open=true` monta el markup de Bootstrap modal
// "a mano" (`.modal.fade.show.d-block` + `.modal-backdrop`), sin depender del JS de Bootstrap.
import { useId } from 'react';
import { AdminReportItem, type ReportData } from './AdminReportItem';

export interface AdminReportsListModalProps {
  /** Controls visibility; when false the modal renders nothing. */
  open: boolean;
  /** Called by the corner X. */
  onClose?: () => void;
  title: string;
  subtitle?: string;
  reports: ReportData[];
  /** Passed to every item as `showProduct` (surfaces listing reports across products). */
  showProductColumn?: boolean;
  /** Header cover image (product surfaces). Mutually exclusive with `headerAvatarUrl` — cover wins, as in the tag. */
  headerCoverImageUrl?: string;
  /** Header avatar image (reported-user surfaces); only rendered when there is no cover. */
  headerAvatarUrl?: string;
  /** Builds each report's "Ver detalle" internal route (the app's `/admin/reports/{id}`). */
  reportTo?: (reportId: number) => string;
  /** Close button aria-label; default = i18n `admin.reports.repeated.modal.close`. */
  closeLabel?: string;
  /** Empty-state text; default = i18n `admin.reports.repeated.modal.empty`. */
  emptyLabel?: string;
  /** Forwarded to every `AdminReportItem`; product row heading. No default here — falls through
   * to `AdminReportItem`'s own (Spanish) default when omitted, same as that component. */
  productLabel?: string;
  /** Forwarded to every `AdminReportItem`; reporter row heading. */
  reporterLabel?: string;
  /** Forwarded to every `AdminReportItem`; reason row heading. */
  reasonRowLabel?: string;
  /** Forwarded to every `AdminReportItem`; comment row heading. */
  commentsLabel?: string;
  /** Forwarded to every `AdminReportItem`; "view detail" CTA label. */
  viewDetailLabel?: string;
}

/** Large scrollable modal listing repeated reports (of a product or a reported user) as stacked AdminReportItem cards, with its own empty state. */
export function AdminReportsListModal({
  open,
  onClose,
  title,
  subtitle,
  reports,
  showProductColumn,
  headerCoverImageUrl,
  headerAvatarUrl,
  reportTo,
  closeLabel = 'Cerrar',
  emptyLabel = 'No hay reportes para mostrar.',
  productLabel,
  reporterLabel,
  reasonRowLabel,
  commentsLabel,
  viewDetailLabel,
}: AdminReportsListModalProps) {
  const labelId = useId();

  if (!open) {
    return null;
  }

  return (
    <>
      <div
        className="modal fade show d-block admin-reports-modal"
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby={labelId}
      >
        <div className="modal-dialog modal-dialog-centered modal-dialog-scrollable modal-lg">
          <div className="modal-content border-0 shadow-lg rounded-4">
            <div className="modal-header admin-reports-modal__header">
              {headerCoverImageUrl ? (
                <img className="admin-reports-modal__cover" src={headerCoverImageUrl} alt="" />
              ) : headerAvatarUrl ? (
                <img className="admin-reports-modal__avatar" src={headerAvatarUrl} alt="" />
              ) : null}
              <div className="admin-reports-modal__heading">
                <h5 className="modal-title admin-reports-modal__title" id={labelId}>
                  <i className="bi bi-flag" aria-hidden="true" />
                  {title}
                </h5>
                {subtitle && <p className="admin-reports-modal__subtitle">{subtitle}</p>}
              </div>
              <button type="button" className="btn-close" aria-label={closeLabel} onClick={onClose} />
            </div>

            <div className="modal-body admin-reports-modal__body">
              {reports.length === 0 ? (
                <p className="admin-reports-modal__empty">{emptyLabel}</p>
              ) : (
                <ul className="admin-report-item-list">
                  {reports.map((report) => (
                    <AdminReportItem
                      key={report.id}
                      report={report}
                      showProduct={showProductColumn}
                      detailTo={reportTo?.(report.id)}
                      productLabel={productLabel}
                      reporterLabel={reporterLabel}
                      reasonRowLabel={reasonRowLabel}
                      commentsLabel={commentsLabel}
                      viewDetailLabel={viewDetailLabel}
                    />
                  ))}
                </ul>
              )}
            </div>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
