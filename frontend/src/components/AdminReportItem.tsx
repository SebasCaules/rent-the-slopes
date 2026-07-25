// AdminReportItem — port §3 (`ola 3`, S-F3.0). Adaptado del port
// (`.design-sync/rts-react/src/components/AdminReportItem.tsx`) con el delta estándar
// (`_ANEXO-reconciliacion-port.md §2`) más un fix puntual señalado por el propio anexo
// (fila `AdminReportItem`, columna "notas"):
//
// - D-a (i18n): las props de texto (`productLabel`, `reporterLabel`, `reasonRowLabel`,
//   `commentsLabel`, `viewDetailLabel`) mantienen su default en español como fallback —
//   las pantallas pasan `t('admin.report.item.*')` (mismas keys que `admin-report-item.tag`).
//   Fix del anexo: en el port, el label de status ("Pendiente"/"Resuelto"/"Rechazado") era un
//   `STATUS_LABEL` interno hardcodeado y NO overridable — la fuente real (`admin-report-item.tag`)
//   siempre lo resuelve vía `<spring:message code="report.status.${report.status}">`. Acá pasa a
//   ser un campo del propio `ReportData` (`statusLabel`, ya resuelto por el caller), igual que
//   `reasonLabel` ya lo era en el port. `STATUS_CLASS`/`REASON_MODIFIER` siguen siendo mapas
//   internos: no son texto, solo eligen la clase CSS a partir del enum (igual que `ProductBadge`).
// - D-b (links): `productHref`/`detailHref` (siempre destinos internos — `/products/{id}` y
//   `/admin/reports/{id}`) pasan a `productTo`/`detailTo` y se resuelven con `<Link>` de React
//   Router en lugar de `<a href>`. Sin destino (ninguno de los dos casos reales lo deja sin
//   valor, pero la prop es opcional), renderiza un `<span>` con las mismas clases en vez de un
//   `<Link to="#">` — `to="#"` resuelve al pathname ACTUAL en React Router (no a un href literal
//   `"#"`), así que un fallback "sin destino" real necesita no ser un link.
import type { MouseEventHandler } from 'react';
import { Link } from 'react-router-dom';
import { cx } from '../lib/cx';

export type ReportStatusName = 'PENDING' | 'RESOLVED' | 'REJECTED';

export type ReportReasonName =
  | 'INAPPROPRIATE_CONTENT'
  | 'FRAUDULENT_LISTING'
  | 'MISLEADING_INFO'
  | 'PROHIBITED_ITEM'
  | 'SPAM_DUPLICATE'
  | 'OTHER';

const STATUS_CLASS: Record<ReportStatusName, string> = {
  PENDING: 'admin-report-badge--pending',
  RESOLVED: 'admin-report-badge--resolved',
  REJECTED: 'admin-report-badge--rejected',
};

const REASON_MODIFIER: Record<ReportReasonName, string> = {
  INAPPROPRIATE_CONTENT: 'reason-chip--inappropriate',
  FRAUDULENT_LISTING: 'reason-chip--fraudulent',
  MISLEADING_INFO: 'reason-chip--misleading',
  PROHIBITED_ITEM: 'reason-chip--prohibited',
  SPAM_DUPLICATE: 'reason-chip--spam',
  OTHER: 'reason-chip--other',
};

/** Minimal report shape the card reads (fields only — no domain entity). */
export interface ReportData {
  id: number;
  /** Drives the status badge color modifier (CSS only). */
  statusName: ReportStatusName;
  /** Localized status text shown inside the badge (i18n `report.status.{statusName}`). */
  statusLabel: string;
  /** Pre-formatted creation date (the tag used `pawfn:fmtDateTime`, e.g. "24/07/2026 14:30"). */
  dateText: string;
  productTitle?: string;
  /** Product link target (the app's `/products/{id}`); the title anchor renders without a link when omitted. */
  productTo?: string;
  /** Product cover thumbnail; a placeholder cover renders when omitted. */
  productImageUrl?: string;
  reporterEmail?: string;
  /** Reporter avatar; an icon placeholder renders when omitted. */
  reporterAvatarUrl?: string;
  /** Drives the reason chip color (`.reason-chip--{slug}`). */
  reasonName: ReportReasonName;
  /** Localized reason text shown inside the chip (i18n `report.reason.{reasonName}`). */
  reasonLabel: string;
  comment?: string;
}

export interface AdminReportItemProps {
  report: ReportData;
  /** Renders the product row (surfaces that list reports across products). */
  showProduct?: boolean;
  /** "Ver detalle" CTA target (the app's `/admin/reports/{id}`). */
  detailTo?: string;
  onDetail?: MouseEventHandler<HTMLAnchorElement>;
  /** Product row heading; default = i18n `admin.report.item.product`. */
  productLabel?: string;
  /** Reporter row heading; default = i18n `admin.report.item.reporter`. */
  reporterLabel?: string;
  /** Reason row heading; default = i18n `admin.report.item.reason`. */
  reasonRowLabel?: string;
  /** Comment row heading; default = i18n `admin.report.item.comments`. */
  commentsLabel?: string;
  /** CTA label; default = i18n `admin.report.item.viewDetail`. */
  viewDetailLabel?: string;
  /** Fallback cover shown when `productImageUrl` is absent (the tag's static asset). */
  productPlaceholderUrl?: string;
}

/** Canonical "one report in a list" card: #id + status badge + date header, product/reporter/reason/comment definition list and a "view detail" CTA. */
export function AdminReportItem({
  report,
  showProduct,
  detailTo,
  onDetail,
  productLabel = 'Producto',
  reporterLabel = 'Reportado por',
  reasonRowLabel = 'Motivo',
  commentsLabel = 'Comentarios',
  viewDetailLabel = 'Ver detalle',
  productPlaceholderUrl = '/assets/images/product-placeholder.jpg',
}: AdminReportItemProps) {
  return (
    <li className="admin-report-item">
      <div className="admin-report-item__head">
        <span className="admin-report-item__id">#{report.id}</span>
        <span className={cx('admin-report-badge', STATUS_CLASS[report.statusName] ?? STATUS_CLASS.REJECTED)}>
          {report.statusLabel}
        </span>
        <span className="admin-report-item__date">
          <i className="bi bi-clock" aria-hidden="true" />
          {report.dateText}
        </span>
      </div>

      <dl className="admin-report-item__meta">
        {showProduct && (
          <div className="admin-report-item__meta-row">
            <dt>{productLabel}</dt>
            <dd className="admin-report-item__media-cell">
              {report.productImageUrl ? (
                <img
                  className="admin-report-item__cover"
                  src={report.productImageUrl}
                  alt={report.productTitle ?? ''}
                />
              ) : (
                <img
                  className="admin-report-item__cover admin-report-item__cover--placeholder"
                  src={productPlaceholderUrl}
                  alt=""
                />
              )}
              {report.productTo ? (
                <Link to={report.productTo} className="admin-report-item__link">
                  {report.productTitle}
                </Link>
              ) : (
                <span className="admin-report-item__link">{report.productTitle}</span>
              )}
            </dd>
          </div>
        )}

        <div className="admin-report-item__meta-row">
          <dt>{reporterLabel}</dt>
          <dd className="admin-report-item__media-cell">
            {report.reporterAvatarUrl ? (
              <img className="admin-report-item__avatar" src={report.reporterAvatarUrl} alt="" />
            ) : (
              <span
                className="admin-report-item__avatar admin-report-item__avatar--placeholder"
                aria-hidden="true"
              >
                <i className="bi bi-person-fill" />
              </span>
            )}
            <span className="admin-report-item__reporter-email">{report.reporterEmail}</span>
          </dd>
        </div>

        <div className="admin-report-item__meta-row">
          <dt>{reasonRowLabel}</dt>
          <dd>
            <span className={cx('reason-chip', REASON_MODIFIER[report.reasonName])}>
              <span className="reason-chip__dot" aria-hidden="true" />
              {report.reasonLabel}
            </span>
          </dd>
        </div>

        {report.comment && (
          <div className="admin-report-item__meta-row">
            <dt>{commentsLabel}</dt>
            <dd className="admin-report-item__comment">{report.comment}</dd>
          </div>
        )}
      </dl>

      <div className="admin-report-item__actions">
        {detailTo ? (
          <Link to={detailTo} className="btn btn-custom btn-outline-custom btn-sm-custom" onClick={onDetail}>
            <i className="bi bi-eye-fill btn-custom__icon" aria-hidden="true" />
            {viewDetailLabel}
          </Link>
        ) : (
          <span className="btn btn-custom btn-outline-custom btn-sm-custom disabled">
            <i className="bi bi-eye-fill btn-custom__icon" aria-hidden="true" />
            {viewDetailLabel}
          </span>
        )}
      </div>
    </li>
  );
}
