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
  /** Builds each report's "Ver detalle" href (the app's /admin/reports/{id}). */
  reportHref?: (reportId: number) => string;
  /** Close button aria-label; default = i18n `admin.reports.repeated.modal.close`. */
  closeLabel?: string;
  /** Empty-state text; default = i18n `admin.reports.repeated.modal.empty`. */
  emptyLabel?: string;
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
  reportHref,
  closeLabel = 'Cerrar',
  emptyLabel = 'No hay reportes para mostrar.',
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
                      detailHref={reportHref?.(report.id)}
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
