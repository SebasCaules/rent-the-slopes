// RentActionPanel — adaptado del port (`.design-sync/rts-react/src/components/RentActionPanel.tsx`)
// para S-F2.3 (`04 V4 §3`, `05 §S-F2.3`). El componente de estado más grande del proyecto: la
// matriz completa (role x RentStatus) de `webapp/.../WEB-INF/tags/rent-action-panel.tag`.
//
// Deltas contra el port (`_ANEXO-reconciliacion-port.md`-style, documentados acá porque el
// componente es nuevo en `src/components`):
//
// - D-a (i18n): el port hardcodeaba ~70 strings como constantes de módulo en español (objeto
//   `M`). Acá son props opcionales que MANTIENEN el string en español como default/fallback
//   (mismo patrón que `RentCard`/`ProductCard`) — las pantallas pasan `t('rentManage....')`.
// - Fix tipo `paymentMethod`: el port usaba `'CASH' | 'BANK_TRANSFER'`, pero el DTO real
//   (`api/queries/rentManage.ts`, mismo `PaymentMethod` que `test/msw/fixtures.ts`) tiene los
//   valores `'CASH' | 'UPLOAD'` — `UPLOAD` es "pagó con comprobante subido" (transferencia con
//   proof), no el nombre del método bancario. Se corrige acá para que el componente hable el
//   mismo vocabulario que la API.
// - Fix A-01 (preservado del port, NO revertir): el `.tag` legacy no tiene rama para
//   RETURNED/RETURN_LATE — caen al `otherwise` y muestran "Reserva cancelada". Acá SÍ hay una
//   rama dedicada para cada uno (`status.returned.*`/`status.returnLate.*` en `rentManage.json`).
// - FX-13: el modal de resultado post accept/reject ya NO es un tercer shell de modal hecho a
//   mano — compone `<FeedbackModal>` (body ahora acepta `ReactNode` para poder embeber el
//   copy-chip del email del arrendatario en el caso "accepted").
// - Copy-to-clipboard: usa el helper HTTP-safe `copyToClipboard` (`lib/clipboard.ts`), nunca
//   `navigator.clipboard` directo (`docs/views-and-jsp.md` — el deploy de cátedra es HTTP).
import { useState } from 'react';
import type { ReactNode } from 'react';
import { cx } from '../lib/cx';
import { copyToClipboard } from '../lib/clipboard';
import { Button } from './Button';
import { ConfirmModal } from './ConfirmModal';
import { FeedbackModal } from './FeedbackModal';
import { ImageUpload } from './ImageUpload';
import { SelectedPickupSpot } from './SelectedPickupSpot';
import type { PickupSpot } from './SelectedPickupSpot';
import type { RentStatus } from '../lib/domain';

export type RentRole = 'provider' | 'renter';
/** Effective payment method once PAYMENT_PENDING+: UPLOAD = transfer w/ proof, CASH = no proof. Matches the API `PaymentMethod`. */
export type RentPaymentMethod = 'CASH' | 'UPLOAD';
/** Snapshot of the methods offered when the rent was created. */
export type RentPaymentPreference = 'CASH' | 'BANK_TRANSFER' | 'BOTH';

/** Max size of the payment-proof upload (10 MB, mirrored server-side). */
const PROOF_MAX_BYTES = 10 * 1024 * 1024;

/** PDF viewer zoom bounds (same constants as rent-manage.js). */
const ZOOM_DEFAULT = 100;
const ZOOM_MIN = 50;
const ZOOM_MAX = 250;
const ZOOM_STEP = 25;

export interface RentActionPanelProps {
  /** Which side of the rent is viewing the panel. */
  role: RentRole;
  status: RentStatus;
  /** URL of the uploaded payment proof (provider PAYMENT_PENDING viewer). */
  paymentProofImageUrl?: string;
  /** Render the PDF iframe viewer directly instead of trying the <img> first. */
  paymentProofIsPdf?: boolean;
  paymentMethod?: RentPaymentMethod;
  /** Snapshot offered at booking; BOTH lets the renter choose in APPROVED. */
  paymentPreference?: RentPaymentPreference;
  renterEmail?: string;
  providerEmail?: string;
  providerCbu?: string;
  selectedPickupSpot?: PickupSpot | null;
  /** Heading label for the selected-pickup-spot block; default = i18n `selectedPickupSpot.label`. */
  selectedPickupSpotLabelText?: string;
  /** Renter terminal states: show the review CTA. */
  canReview?: boolean;
  /** Preformatted date the renter may initiate the return from (waiting body). */
  returnDueDateText?: string;
  canInitiateReturn?: boolean;
  /** Set after a provider PATCH .../{id} {status: APPROVED|REJECTED}: opens the inline result modal. */
  responded?: 'accepted' | 'rejected';
  onDismissResult?: () => void;
  onAccept?: () => void;
  onReject?: () => void;
  onCancel?: () => void;
  onInitiateReturn?: () => void;
  onConfirmReturn?: () => void;
  onAcceptPayment?: () => void;
  onCancelPayment?: () => void;
  onMarkPaidExternally?: () => void;
  onChoosePaymentMethod?: (method: RentPaymentMethod) => void;
  /** Fires on every file-picker change (keeps the caller's picked-file state in sync); `null` clears the selection. */
  onUploadProof?: (file: File | null) => void;
  /** "Confirmar pago" click (transfer sub-block): caller runs POST /images -> PATCH {paymentMethod:UPLOAD, paymentImageId, status:PAYMENT_PENDING}. No confirm modal — picking/attaching a file isn't a terminal action. */
  onInitiatePayment?: () => void;
  onReview?: () => void;

  /* --- i18n text overrides (D-a): Spanish defaults kept as fallback; screens pass t(). --- */
  actionInfoText?: string;
  actionRejectText?: string;
  actionAcceptText?: string;
  actionIrreversibleText?: string;
  confirmAcceptMessageText?: string;
  confirmRejectMessageText?: string;
  ctaAcceptText?: string;
  ctaRejectText?: string;
  confirmTitleText?: string;
  confirmCancelBtnText?: string;
  providerApprovedTitleText?: string;
  providerApprovedBodyText?: string;
  providerApprovedBodyNoCbuText?: string;
  actionCancelText?: string;
  confirmCancelMessageText?: string;
  confirmCancelCtaText?: string;
  rejectedTitleText?: string;
  rejectedBodyText?: string;
  providerPayPendingTitleText?: string;
  providerPayPendingBodyText?: string;
  providerPayPendingBodyCashText?: string;
  providerPayPendingCashTitleText?: string;
  providerPayPendingCashBodyText?: string;
  proofLabelText?: string;
  proofOpenNewTabText?: string;
  proofZoomInText?: string;
  proofZoomOutText?: string;
  actionCancelPaymentText?: string;
  actionAcceptPaymentText?: string;
  confirmCancelPaymentMessageText?: string;
  confirmCancelPaymentCtaText?: string;
  confirmAcceptPaymentMessageText?: string;
  confirmAcceptPaymentCtaText?: string;
  providerPayAcceptedTitleText?: string;
  providerPayAcceptedBodyText?: string;
  providerReturnPendingTitleText?: string;
  providerReturnPendingBodyText?: string;
  actionConfirmReturnText?: string;
  confirmConfirmReturnMessageText?: string;
  confirmConfirmReturnCtaText?: string;
  acceptanceExpiredProviderTitleText?: string;
  acceptanceExpiredProviderBodyText?: string;
  acceptanceExpiredRenterTitleText?: string;
  acceptanceExpiredRenterBodyText?: string;
  expiredTitleText?: string;
  expiredBodyText?: string;
  cancelledTitleText?: string;
  cancelledBodyText?: string;
  /** Fix A-01: RETURNED gets its own title/body (never falls through to `cancelledTitleText`). */
  returnedTitleText?: string;
  returnedBodyText?: string;
  /** Fix A-01: RETURN_LATE gets its own title/body (never falls through to `cancelledTitleText`). */
  returnLateTitleText?: string;
  returnLateBodyText?: string;
  renterPendingTitleText?: string;
  renterPendingBodyText?: string;
  renterApprovedTitleText?: string;
  chooseTitleText?: string;
  chooseBankTransferText?: string;
  chooseCashText?: string;
  renterApprovedBodyText?: string;
  cbuLabelText?: string;
  copyCbuText?: string;
  copyEmailText?: string;
  proofCtaText?: string;
  proofHintText?: string;
  proofSizeErrorText?: string;
  /** Dropzone selection-summary shown before a proof file is chosen (default fallback in Spanish; screen should pass `t(...)`). */
  proofNoFileText?: string;
  previewAltText?: string;
  removeImageAriaText?: string;
  actionInitiatePaymentText?: string;
  renterApprovedBodyCashText?: string;
  noCbuContactText?: string;
  actionMarkPaidExternalText?: string;
  confirmMarkPaidMessageText?: string;
  confirmMarkPaidCtaText?: string;
  renterRejectedTitleText?: string;
  renterRejectedBodyText?: string;
  renterPayPendingTitleText?: string;
  renterPayPendingBodyText?: string;
  renterPayAcceptedTitleText?: string;
  renterPayAcceptedBodyReadyText?: string;
  renterPayAcceptedBodyWaitingText?: (date: string) => string;
  actionInitiateReturnText?: string;
  confirmInitiateReturnMessageText?: string;
  confirmInitiateReturnCtaText?: string;
  renterReturnPendingTitleText?: string;
  renterReturnPendingBodyText?: string;
  reviewCtaText?: string;
  resultAcceptedTitleText?: string;
  resultAcceptedContactText?: string;
  resultRejectedTitleText?: string;
  resultRejectedBodyText?: string;
  confirmUnderstandText?: string;
}

/** Status card shared by every terminal/info branch of the panel. */
function StatusCard({
  tone,
  icon,
  title,
  body,
  className,
}: {
  tone: 'approved' | 'rejected';
  icon: string;
  title: ReactNode;
  body: ReactNode;
  className?: string;
}) {
  return (
    <div className={cx('status-card', `status-card--${tone}`, className)}>
      <div className="status-card__icon">
        <i className={icon} />
      </div>
      <div>
        <p className="status-card__title">{title}</p>
        <p className="status-card__body mb-0">{body}</p>
      </div>
    </div>
  );
}

/**
 * Action area of the rent-manage page: the full (role x RentStatus) state matrix —
 * provider accept/reject/payment-review/return-confirm flows and renter
 * cancel/pay(upload-or-cash)/return flows — plus the confirmation modals and the
 * post-respond result modal. Callback props replace the JSP's hidden forms; every
 * PATCH body decision is the caller's (`lib/rentActions.ts`), this component only asks.
 */
export function RentActionPanel({
  role,
  status,
  paymentProofImageUrl,
  paymentProofIsPdf,
  paymentMethod,
  paymentPreference,
  renterEmail,
  providerEmail,
  providerCbu,
  selectedPickupSpot,
  selectedPickupSpotLabelText = 'Punto de retiro elegido',
  canReview,
  returnDueDateText,
  canInitiateReturn,
  responded,
  onDismissResult,
  onAccept,
  onReject,
  onCancel,
  onInitiateReturn,
  onConfirmReturn,
  onAcceptPayment,
  onCancelPayment,
  onMarkPaidExternally,
  onChoosePaymentMethod,
  onUploadProof,
  onInitiatePayment,
  onReview,
  actionInfoText = 'Si aceptás, coordína la entrega con el arrendatario por email. Si rechazás, se le avisará automáticamente.',
  actionRejectText = 'Rechazar',
  actionAcceptText = 'Aceptar reserva',
  actionIrreversibleText = 'Esta acción no puede deshacerse.',
  confirmAcceptMessageText = '¿Confirmás que querés aceptar la reserva? El arrendatario recibirá un email de confirmación. Luego deberás contactarlo para coordinar la entrega.',
  confirmRejectMessageText = '¿Confirmás que querés rechazar la solicitud? El arrendatario recibirá una notificación por email y puede buscar otras opciones.',
  ctaAcceptText = 'Aceptar reserva',
  ctaRejectText = 'Rechazar solicitud',
  confirmTitleText = '¿Confirmar respuesta?',
  confirmCancelBtnText = 'Cancelar',
  providerApprovedTitleText = 'Reserva aceptada',
  providerApprovedBodyText = 'Esperando que el arrendatario confirme el pago.',
  providerApprovedBodyNoCbuText = 'Esperando que el arrendatario coordine el pago con vos.',
  actionCancelText = 'Cancelar reserva',
  confirmCancelMessageText = '¿Estás seguro/a de que querés cancelar esta reserva?',
  confirmCancelCtaText = 'Sí, cancelar',
  rejectedTitleText = 'Rechazaste esta reserva',
  rejectedBodyText = 'El arrendatario fue notificado por email y puede buscar otras opciones en la plataforma.',
  providerPayPendingTitleText = 'Pago informado',
  providerPayPendingBodyText = 'Revisá el comprobante adjunto y confirmá si aceptás el pago.',
  providerPayPendingBodyCashText = 'El arrendatario marcó la reserva como pagada por afuera (coordinada sin CBU).',
  providerPayPendingCashTitleText = 'Pago coordinado por afuera',
  providerPayPendingCashBodyText = 'No hay comprobante adjunto. Confirmá la aceptación solo si efectivamente recibiste el pago.',
  proofLabelText = 'Comprobante de pago',
  proofOpenNewTabText = 'Abrir en nueva pestaña',
  proofZoomInText = 'Aumentar zoom',
  proofZoomOutText = 'Reducir zoom',
  actionCancelPaymentText = 'Cancelar pago',
  actionAcceptPaymentText = 'Aceptar pago',
  confirmCancelPaymentMessageText = '¿Estás seguro/a de que querés cancelar el proceso de pago?',
  confirmCancelPaymentCtaText = 'Sí, cancelar pago',
  confirmAcceptPaymentMessageText = '¿Confirmás que recibíste el pago?',
  confirmAcceptPaymentCtaText = 'Sí, confirmar pago',
  providerPayAcceptedTitleText = 'Pago confirmado',
  providerPayAcceptedBodyText = 'El pago fue confirmado. Coordiná con el arrendatario para entregarle el producto.',
  providerReturnPendingTitleText = 'Devolución iniciada',
  providerReturnPendingBodyText = 'El arrendatario indicó que devolvió el producto. Verificá la recepción y confirmala.',
  actionConfirmReturnText = 'Confirmar devolución',
  confirmConfirmReturnMessageText = '¿Confirmás que recibiste el producto de vuelta?',
  confirmConfirmReturnCtaText = 'Sí, lo recibí',
  acceptanceExpiredProviderTitleText = 'No revisaste el pago a tiempo',
  acceptanceExpiredProviderBodyText = 'El bloque empezó sin que confirmaras el pago, así que la reserva caducó automáticamente.',
  acceptanceExpiredRenterTitleText = 'El proveedor no revisó el pago a tiempo',
  acceptanceExpiredRenterBodyText = 'El bloque empezó sin que el proveedor confirmara tu pago, así que la reserva caducó automáticamente.',
  expiredTitleText = 'Reserva caducada',
  expiredBodyText = 'La reserva caducó porque el flujo (aceptación, pago o confirmación) no se completó antes del inicio del bloque.',
  cancelledTitleText = 'Reserva cancelada',
  cancelledBodyText = 'Esta reserva fue cancelada.',
  returnedTitleText = 'Devolución confirmada',
  returnedBodyText = 'Devolución completada y confirmada.',
  returnLateTitleText = 'Devolución tardía',
  returnLateBodyText = 'La devolución venció sin ser confirmada.',
  renterPendingTitleText = 'Tu solicitud está en revisión',
  renterPendingBodyText = 'El proveedor revisará tu solicitud y te notificará cuando tome una decisión.',
  renterApprovedTitleText = '¡Tu solicitud fue aceptada!',
  chooseTitleText = '¿Cómo querés pagar?',
  chooseBankTransferText = 'Transferencia bancaria',
  chooseCashText = 'Efectivo',
  renterApprovedBodyText = 'Para confirmar la reserva, adjuntá el comprobante de pago.',
  cbuLabelText = 'CBU del proveedor',
  copyCbuText = 'Copiar CBU',
  copyEmailText = 'Copiar email',
  proofCtaText = 'Seleccioná un archivo',
  proofHintText = 'PNG, JPG o PDF • máx. 10 MB',
  proofSizeErrorText = 'El comprobante no puede superar los 10 MB.',
  proofNoFileText = 'No seleccionaste imágenes todavía.',
  previewAltText = 'Vista previa del comprobante',
  removeImageAriaText = 'Eliminar imagen',
  actionInitiatePaymentText = 'Confirmar pago',
  renterApprovedBodyCashText = 'Coordiná el pago en efectivo con el proveedor. Cuando reciba el pago, confirmará la reserva.',
  noCbuContactText = 'Coordiná el pago con el proveedor por email.',
  actionMarkPaidExternalText = 'Ya pagué',
  confirmMarkPaidMessageText = 'Solo marcá esta reserva como pagada si ya coordinaste el pago con el proveedor. El proveedor recibirá la notificación y deberá confirmar.',
  confirmMarkPaidCtaText = 'Marcar como pagada',
  renterRejectedTitleText = 'Solicitud rechazada',
  renterRejectedBodyText = 'El proveedor rechazó tu solicitud. Podés buscar otras opciones en la plataforma.',
  renterPayPendingTitleText = 'Pago informado',
  renterPayPendingBodyText = 'El proveedor está revisando tu pago.',
  renterPayAcceptedTitleText = 'Pago confirmado',
  renterPayAcceptedBodyReadyText = 'El período de alquiler terminó. Cuando devolvás el producto al propietario, presioná el botón para iniciar la devolución.',
  renterPayAcceptedBodyWaitingText = (date: string) =>
    `El pago fue confirmado. Coordiná con el propietario para recibir el producto. Vas a poder iniciar la devolución a partir del ${date}.`,
  actionInitiateReturnText = 'Iniciar devolución',
  confirmInitiateReturnMessageText = '¿Confirmás que devolviste el producto al proveedor?',
  confirmInitiateReturnCtaText = 'Sí, lo devolví',
  renterReturnPendingTitleText = 'Devolución en proceso',
  renterReturnPendingBodyText = 'El proveedor debe confirmar que recibió el producto de vuelta.',
  reviewCtaText = 'Calificá el producto',
  resultAcceptedTitleText = '¡Reserva aceptada!',
  resultAcceptedContactText = 'El arrendatario fue notificado. Contactate para coordinar la entrega:',
  resultRejectedTitleText = 'Solicitud rechazada',
  resultRejectedBodyText = 'El arrendatario fue notificado por email y puede buscar otras opciones en la plataforma.',
  confirmUnderstandText = 'Entendido',
}: RentActionPanelProps) {
  const isProvider = role === 'provider';

  // One open flag per confirm modal (the JSP reused 7 <paw:confirm-modal> shells).
  const [respondAction, setRespondAction] = useState<'accept' | 'reject' | null>(null);
  const [cancelOpen, setCancelOpen] = useState(false);
  const [acceptPaymentOpen, setAcceptPaymentOpen] = useState(false);
  const [cancelPaymentOpen, setCancelPaymentOpen] = useState(false);
  const [initiateReturnOpen, setInitiateReturnOpen] = useState(false);
  const [confirmReturnOpen, setConfirmReturnOpen] = useState(false);
  const [markPaidOpen, setMarkPaidOpen] = useState(false);

  // Renter APPROVED with snapshot BOTH: which payment block is visible.
  const [paymentChoice, setPaymentChoice] = useState<'transfer' | 'cash'>('transfer');

  // Payment-proof upload (renter APPROVED, transfer block).
  const [proofFile, setProofFile] = useState<File | null>(null);
  const [proofPreviewUrl, setProofPreviewUrl] = useState<string | null>(null);
  const [proofSizeError, setProofSizeError] = useState(false);

  // Payment-proof viewer (provider PAYMENT_PENDING): img first, PDF iframe on error.
  const [proofImgLoaded, setProofImgLoaded] = useState(false);
  const [pdfMode, setPdfMode] = useState(paymentProofIsPdf === true);
  const [pdfZoom, setPdfZoom] = useState<number | null>(null);
  const [pdfVersion, setPdfVersion] = useState(1);

  // Copy-to-clipboard feedback (which chip is flashing the check icon).
  const [copiedKey, setCopiedKey] = useState<string | null>(null);

  const copyText = (text: string, key: string) => {
    void copyToClipboard(text).then(() => {
      setCopiedKey(key);
      window.setTimeout(() => setCopiedKey((c) => (c === key ? null : c)), 1500);
    });
  };

  const copyChip = (
    text: string,
    key: string,
    copyTitle: string,
    options?: { mailto?: boolean; small?: boolean; chipClassName?: string },
  ) => {
    const linkClass = cx(
      'renter-email-chip__link',
      options?.small !== false && 'renter-email-chip__link--sm',
    );
    return (
      <div className={cx('renter-email-chip', options?.chipClassName)}>
        {options?.mailto ? (
          <a href={`mailto:${text}`} className={linkClass}>
            {text}
          </a>
        ) : (
          <span className={linkClass}>{text}</span>
        )}
        <button
          type="button"
          className="btn-copy-email renter-email-chip__copy"
          title={copyTitle}
          onClick={() => copyText(text, key)}
        >
          <i
            className={copiedKey === key ? 'bi bi-check2' : 'bi bi-clipboard'}
            style={copiedKey === key ? { color: 'var(--color-success)' } : undefined}
          />
        </button>
      </div>
    );
  };

  const handleProofFiles = (files: File[]) => {
    const file = files[0] ?? null;
    if (proofPreviewUrl) {
      URL.revokeObjectURL(proofPreviewUrl);
      setProofPreviewUrl(null);
    }
    if (!file) {
      setProofFile(null);
      setProofSizeError(false);
      onUploadProof?.(null);
      return;
    }
    if (file.size > PROOF_MAX_BYTES) {
      setProofFile(null);
      setProofSizeError(true);
      onUploadProof?.(null);
      return;
    }
    setProofSizeError(false);
    setProofFile(file);
    onUploadProof?.(file);
    if (file.type !== 'application/pdf') {
      setProofPreviewUrl(URL.createObjectURL(file));
    }
  };

  const clearProofPreview = () => {
    if (proofPreviewUrl) URL.revokeObjectURL(proofPreviewUrl);
    setProofPreviewUrl(null);
    setProofFile(null);
    setProofSizeError(false);
    onUploadProof?.(null);
  };

  const stepPdfZoom = (dir: 1 | -1) => {
    setPdfZoom((z) => {
      const next = z == null ? ZOOM_DEFAULT + dir * ZOOM_STEP : z + dir * ZOOM_STEP;
      return Math.max(ZOOM_MIN, Math.min(ZOOM_MAX, next));
    });
    setPdfVersion((v) => v + 1);
  };

  const pdfSrc = (url: string) =>
    pdfZoom == null
      ? `${url}?_v=${pdfVersion}#toolbar=0&navpanes=0&view=FitH`
      : `${url}?_v=${pdfVersion}#toolbar=0&navpanes=0&zoom=${pdfZoom}`;

  /** Provider PAYMENT_PENDING proof viewer: <img> with is-loaded, PDF iframe fallback. */
  const proofViewer = paymentProofImageUrl ? (
    <div className="d-flex flex-column align-items-center mb-3 w-100 payment-proof-frame">
      {!paymentProofIsPdf && (
        <img
          src={paymentProofImageUrl}
          alt={proofLabelText}
          className={cx(
            'img-fluid rounded-3 border payment-image-preview',
            proofImgLoaded && 'is-loaded',
            pdfMode && 'is-hidden',
          )}
          data-payment-proof-img="true"
          onLoad={() => setProofImgLoaded(true)}
          onError={() => setPdfMode(true)}
        />
      )}
      <div className={cx('payment-proof-pdf-embed rounded-3 border', !pdfMode && 'is-hidden')}>
        <div className="payment-proof-pdf-embed__bar">
          <div className="payment-proof-pdf-embed__zoom">
            <button
              type="button"
              className="payment-proof-pdf-embed__zoom-btn"
              aria-label={proofZoomOutText}
              title={proofZoomOutText}
              disabled={pdfZoom != null && pdfZoom <= ZOOM_MIN}
              onClick={() => stepPdfZoom(-1)}
            >
              <i className="bi bi-dash-lg" aria-hidden="true" />
            </button>
            <button
              type="button"
              className="payment-proof-pdf-embed__zoom-btn"
              aria-label={proofZoomInText}
              title={proofZoomInText}
              disabled={pdfZoom != null && pdfZoom >= ZOOM_MAX}
              onClick={() => stepPdfZoom(1)}
            >
              <i className="bi bi-plus-lg" aria-hidden="true" />
            </button>
          </div>
          <a
            href={paymentProofImageUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="payment-proof-pdf-embed__open-tab"
            title={proofOpenNewTabText}
          >
            <i className="bi bi-box-arrow-up-right" aria-hidden="true" />
            <span>{proofOpenNewTabText}</span>
          </a>
        </div>
        {pdfMode && (
          <iframe
            key={pdfVersion}
            src={pdfSrc(paymentProofImageUrl)}
            className="payment-proof-pdf-embed__viewer"
            title={proofLabelText}
          />
        )}
      </div>
    </div>
  ) : null;

  // ==================== PROVIDER VIEW ====================
  const providerView = () => {
    if (status === 'PENDING') {
      return (
        <>
          <p className="text-center mb-3 manage-action__info">{actionInfoText}</p>
          <div className="d-flex justify-content-center gap-3 mb-2">
            <Button
              id="btn-rechazar"
              text={actionRejectText}
              variant="danger-soft"
              className="px-4"
              onClick={() => setRespondAction('reject')}
            />
            <Button
              id="btn-aceptar"
              text={actionAcceptText}
              variant="primary"
              className="px-4"
              onClick={() => setRespondAction('accept')}
            />
          </div>
          <p className="text-center mb-0 manage-action__hint">{actionIrreversibleText}</p>
        </>
      );
    }
    if (status === 'APPROVED') {
      return (
        <>
          <div className="mb-2">
            <StatusCard
              tone="approved"
              icon="bi bi-hourglass-split"
              title={providerApprovedTitleText}
              body={paymentPreference === 'CASH' ? providerApprovedBodyNoCbuText : providerApprovedBodyText}
            />
          </div>
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} label={selectedPickupSpotLabelText} />
          <div className="d-flex justify-content-center mt-3">
            <Button
              id="btn-cancel"
              text={actionCancelText}
              variant="danger-soft"
              className="px-4"
              onClick={() => setCancelOpen(true)}
            />
          </div>
        </>
      );
    }
    if (status === 'REJECTED') {
      return (
        <StatusCard tone="rejected" icon="bi bi-x-circle-fill" title={rejectedTitleText} body={rejectedBodyText} />
      );
    }
    if (status === 'PAYMENT_PENDING') {
      return (
        <>
          <p className="text-center fw-semibold mb-2">{providerPayPendingTitleText}</p>
          <p className="text-center mb-3 manage-action__info">
            {paymentMethod === 'CASH' ? providerPayPendingBodyCashText : providerPayPendingBodyText}
          </p>
          {paymentMethod === 'CASH' && (
            <StatusCard
              tone="approved"
              icon="bi bi-cash-coin"
              title={providerPayPendingCashTitleText}
              body={providerPayPendingCashBodyText}
              className="mb-3"
            />
          )}
          {proofViewer}
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} label={selectedPickupSpotLabelText} />
          <div className="d-flex justify-content-center gap-3">
            <Button
              id="btn-cancel-payment"
              text={actionCancelPaymentText}
              variant="danger-soft"
              className="px-4"
              onClick={() => setCancelPaymentOpen(true)}
            />
            <Button
              id="btn-accept-payment"
              text={actionAcceptPaymentText}
              variant="primary"
              className="px-4"
              onClick={() => setAcceptPaymentOpen(true)}
            />
          </div>
        </>
      );
    }
    if (status === 'PAYMENT_ACCEPTED') {
      return (
        <>
          <StatusCard
            tone="approved"
            icon="bi bi-check-circle-fill"
            title={providerPayAcceptedTitleText}
            body={providerPayAcceptedBodyText}
          />
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} label={selectedPickupSpotLabelText} />
        </>
      );
    }
    if (status === 'RETURN_PENDING') {
      return (
        <>
          <p className="text-center fw-semibold mb-2">{providerReturnPendingTitleText}</p>
          <p className="text-center mb-3 manage-action__info">{providerReturnPendingBodyText}</p>
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} label={selectedPickupSpotLabelText} />
          <div className="d-flex justify-content-center gap-3">
            <Button
              id="btn-confirm-return"
              text={actionConfirmReturnText}
              variant="primary"
              className="px-4"
              onClick={() => setConfirmReturnOpen(true)}
            />
          </div>
        </>
      );
    }
    if (status === 'PAYMENT_ACCEPTANCE_EXPIRED') {
      return (
        <StatusCard
          tone="rejected"
          icon="bi bi-clock-history"
          title={acceptanceExpiredProviderTitleText}
          body={acceptanceExpiredProviderBodyText}
        />
      );
    }
    if (status === 'EXPIRED') {
      return <StatusCard tone="rejected" icon="bi bi-clock-history" title={expiredTitleText} body={expiredBodyText} />;
    }
    // Fix A-01: distinct branches for RETURNED / RETURN_LATE — never fall through to "cancelled".
    if (status === 'RETURNED') {
      return (
        <StatusCard tone="approved" icon="bi bi-check-circle-fill" title={returnedTitleText} body={returnedBodyText} />
      );
    }
    if (status === 'RETURN_LATE') {
      return (
        <StatusCard tone="approved" icon="bi bi-clock-history" title={returnLateTitleText} body={returnLateBodyText} />
      );
    }
    return (
      <StatusCard tone="rejected" icon="bi bi-x-circle-fill" title={cancelledTitleText} body={cancelledBodyText} />
    );
  };

  // ==================== RENTER VIEW ====================
  const renterView = () => {
    if (status === 'PENDING') {
      return (
        <>
          <StatusCard
            tone="approved"
            icon="bi bi-hourglass-split"
            title={renterPendingTitleText}
            body={renterPendingBodyText}
          />
          <div className="d-flex justify-content-center mt-3">
            <Button
              id="btn-cancel"
              text={actionCancelText}
              variant="danger-soft"
              className="px-4"
              onClick={() => setCancelOpen(true)}
            />
          </div>
        </>
      );
    }
    if (status === 'APPROVED') {
      // Methods come from the rent SNAPSHOT: BOTH → choose; single method → straight to it.
      const ppCash = paymentPreference === 'CASH' || paymentPreference === 'BOTH';
      const ppTransfer = paymentPreference === 'BANK_TRANSFER' || paymentPreference === 'BOTH';
      const ppBoth = ppCash && ppTransfer;
      return (
        <>
          <p className="text-center fw-semibold mb-1">{renterApprovedTitleText}</p>
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} label={selectedPickupSpotLabelText} />

          {ppBoth && (
            <>
              <p className="text-center mb-2 manage-action__info">{chooseTitleText}</p>
              <div className="d-flex justify-content-center gap-4 mb-3">
                <div className="form-check">
                  <input
                    className="form-check-input"
                    type="radio"
                    name="paymentMethodChoice"
                    id="pm-choice-transfer"
                    value="transfer"
                    checked={paymentChoice === 'transfer'}
                    onChange={() => {
                      setPaymentChoice('transfer');
                      onChoosePaymentMethod?.('UPLOAD');
                    }}
                  />
                  <label className="form-check-label" htmlFor="pm-choice-transfer">
                    {chooseBankTransferText}
                  </label>
                </div>
                <div className="form-check">
                  <input
                    className="form-check-input"
                    type="radio"
                    name="paymentMethodChoice"
                    id="pm-choice-cash"
                    value="cash"
                    checked={paymentChoice === 'cash'}
                    onChange={() => {
                      setPaymentChoice('cash');
                      onChoosePaymentMethod?.('CASH');
                    }}
                  />
                  <label className="form-check-label" htmlFor="pm-choice-cash">
                    {chooseCashText}
                  </label>
                </div>
              </div>
            </>
          )}

          {/* ===== TRANSFER sub-block (bank transfer + proof upload) ===== */}
          {ppTransfer && (
            <div className={ppBoth && paymentChoice !== 'transfer' ? 'is-hidden' : undefined}>
              <p className="text-center mb-3 manage-action__info">{renterApprovedBodyText}</p>
              {providerCbu && (
                <div className="d-flex flex-column align-items-center mb-3">
                  <p className="text-muted small mb-1">{cbuLabelText}</p>
                  {copyChip(providerCbu, 'cbu', copyCbuText)}
                </div>
              )}
              <ImageUpload
                id="payment-proof-upload"
                title={proofLabelText}
                ctaText={proofCtaText}
                hintText={proofHintText}
                accept="image/png,image/jpeg,application/pdf"
                ctaNewLine
                multiple={false}
                summaryText={proofFile ? proofFile.name : proofNoFileText}
                onFilesSelected={handleProofFiles}
              />
              <p id="payment-proof-size-error" className={cx('text-danger small mt-1', !proofSizeError && 'is-hidden')}>
                {proofSizeErrorText}
              </p>
              <div id="payment-proof-preview-wrap" className={cx('payment-proof-preview-wrap', !proofPreviewUrl && 'is-hidden')}>
                <img
                  id="payment-proof-preview-img"
                  className="payment-proof-preview-img"
                  src={proofPreviewUrl ?? undefined}
                  alt={previewAltText}
                />
                <button
                  type="button"
                  id="payment-proof-preview-del"
                  className="payment-proof-preview-del"
                  aria-label={removeImageAriaText}
                  onClick={clearProofPreview}
                >
                  <i className="bi bi-x-lg" aria-hidden="true" />
                </button>
              </div>
              <div className="d-flex justify-content-center mt-3">
                <Button
                  id="btn-initiate-payment"
                  type="button"
                  text={actionInitiatePaymentText}
                  variant="primary"
                  className="px-4"
                  disabled={!proofFile}
                  onClick={onInitiatePayment}
                />
              </div>
            </div>
          )}

          {/* ===== CASH sub-block (coordinate externally, declare as paid) ===== */}
          {ppCash && (
            <div className={ppBoth && paymentChoice !== 'cash' ? 'is-hidden' : undefined}>
              <p className="text-center mb-3 manage-action__info">{renterApprovedBodyCashText}</p>
              <div className="d-flex flex-column align-items-center mb-3">
                <p className="text-muted small mb-1">{noCbuContactText}</p>
                {copyChip(providerEmail ?? '', 'provider-email-cash', copyEmailText, { mailto: true })}
              </div>
              <div className="d-flex justify-content-center mt-3">
                <Button
                  id="btn-mark-paid-external"
                  text={actionMarkPaidExternalText}
                  variant="primary"
                  className="px-4"
                  onClick={() => setMarkPaidOpen(true)}
                />
              </div>
            </div>
          )}

          {/* Shared cancel (rendered once for all method variants). */}
          <div className="d-flex justify-content-center mt-3">
            <Button
              id="btn-cancel"
              text={actionCancelText}
              variant="danger-soft"
              className="px-4"
              onClick={() => setCancelOpen(true)}
            />
          </div>
        </>
      );
    }
    if (status === 'REJECTED') {
      return (
        <StatusCard
          tone="rejected"
          icon="bi bi-x-circle-fill"
          title={renterRejectedTitleText}
          body={renterRejectedBodyText}
        />
      );
    }
    if (status === 'PAYMENT_PENDING') {
      return (
        <>
          <StatusCard
            tone="approved"
            icon="bi bi-hourglass-split"
            title={renterPayPendingTitleText}
            body={renterPayPendingBodyText}
            className="mb-2"
          />
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} label={selectedPickupSpotLabelText} />
        </>
      );
    }
    if (status === 'PAYMENT_ACCEPTED') {
      return (
        <>
          <p className="text-center fw-semibold mb-1">{renterPayAcceptedTitleText}</p>
          <p className="text-center mb-3 manage-action__info">
            {canInitiateReturn === true
              ? renterPayAcceptedBodyReadyText
              : renterPayAcceptedBodyWaitingText(returnDueDateText ?? '')}
          </p>
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} label={selectedPickupSpotLabelText} />
          <div className="d-flex justify-content-center gap-3 mt-3">
            <Button
              id="btn-initiate-return"
              text={actionInitiateReturnText}
              variant="primary"
              className="px-4"
              disabled={canInitiateReturn !== true}
              onClick={() => setInitiateReturnOpen(true)}
            />
          </div>
        </>
      );
    }
    if (status === 'RETURN_PENDING') {
      return (
        <>
          <StatusCard
            tone="approved"
            icon="bi bi-hourglass-split"
            title={renterReturnPendingTitleText}
            body={renterReturnPendingBodyText}
          />
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} label={selectedPickupSpotLabelText} />
        </>
      );
    }
    // Terminal states.
    let terminalCard: ReactNode;
    if (status === 'PAYMENT_ACCEPTANCE_EXPIRED') {
      terminalCard = (
        <StatusCard
          tone="rejected"
          icon="bi bi-clock-history"
          title={acceptanceExpiredRenterTitleText}
          body={acceptanceExpiredRenterBodyText}
        />
      );
    } else if (status === 'EXPIRED') {
      terminalCard = <StatusCard tone="rejected" icon="bi bi-clock-history" title={expiredTitleText} body={expiredBodyText} />;
    } else if (status === 'RETURNED') {
      // Fix A-01: distinct RETURNED card (never falls through to "cancelled").
      terminalCard = (
        <StatusCard tone="approved" icon="bi bi-check-circle-fill" title={returnedTitleText} body={returnedBodyText} />
      );
    } else if (status === 'RETURN_LATE') {
      // Fix A-01: distinct RETURN_LATE card (never falls through to "cancelled").
      terminalCard = (
        <StatusCard tone="approved" icon="bi bi-clock-history" title={returnLateTitleText} body={returnLateBodyText} />
      );
    } else {
      terminalCard = (
        <StatusCard tone="rejected" icon="bi bi-x-circle-fill" title={cancelledTitleText} body={cancelledBodyText} />
      );
    }
    return (
      <div className="w-100">
        {terminalCard}
        {canReview && (
          <div className="d-flex justify-content-center">
            <Button text={reviewCtaText} variant="primary" className="mt-2" onClick={onReview} />
          </div>
        )}
      </div>
    );
  };

  return (
    <>
      {isProvider ? providerView() : renterView()}

      {/* Confirmation modals (one per action, as the JSP's 7 confirm-modal shells). */}
      <ConfirmModal
        open={initiateReturnOpen}
        body={confirmInitiateReturnMessageText}
        confirmText={confirmInitiateReturnCtaText}
        cancelText={confirmCancelBtnText}
        iconClass="bi bi-box-seam"
        iconTone="success"
        onClose={() => setInitiateReturnOpen(false)}
        onConfirm={() => {
          setInitiateReturnOpen(false);
          onInitiateReturn?.();
        }}
      />
      <ConfirmModal
        open={confirmReturnOpen}
        body={confirmConfirmReturnMessageText}
        confirmText={confirmConfirmReturnCtaText}
        cancelText={confirmCancelBtnText}
        iconClass="bi bi-box-seam-fill"
        iconTone="success"
        onClose={() => setConfirmReturnOpen(false)}
        onConfirm={() => {
          setConfirmReturnOpen(false);
          onConfirmReturn?.();
        }}
      />
      <ConfirmModal
        open={respondAction !== null}
        title={confirmTitleText}
        body={respondAction === 'accept' ? confirmAcceptMessageText : confirmRejectMessageText}
        confirmText={respondAction === 'accept' ? ctaAcceptText : ctaRejectText}
        cancelText={confirmCancelBtnText}
        iconClass={respondAction === 'accept' ? 'bi bi-check-circle-fill' : 'bi bi-x-circle-fill'}
        iconTone={respondAction === 'accept' ? 'success' : 'danger'}
        confirmVariant={respondAction === 'accept' ? 'primary' : 'danger'}
        onClose={() => setRespondAction(null)}
        onConfirm={() => {
          const action = respondAction;
          setRespondAction(null);
          if (action === 'accept') onAccept?.();
          else if (action === 'reject') onReject?.();
        }}
      />
      <ConfirmModal
        open={cancelOpen}
        body={confirmCancelMessageText}
        confirmText={confirmCancelCtaText}
        cancelText={confirmCancelBtnText}
        iconClass="bi bi-exclamation-circle-fill"
        iconTone="danger"
        confirmVariant="danger"
        onClose={() => setCancelOpen(false)}
        onConfirm={() => {
          setCancelOpen(false);
          onCancel?.();
        }}
      />
      <ConfirmModal
        open={acceptPaymentOpen}
        body={confirmAcceptPaymentMessageText}
        confirmText={confirmAcceptPaymentCtaText}
        cancelText={confirmCancelBtnText}
        iconClass="bi bi-check-circle-fill"
        iconTone="success"
        onClose={() => setAcceptPaymentOpen(false)}
        onConfirm={() => {
          setAcceptPaymentOpen(false);
          onAcceptPayment?.();
        }}
      />
      <ConfirmModal
        open={cancelPaymentOpen}
        body={confirmCancelPaymentMessageText}
        confirmText={confirmCancelPaymentCtaText}
        cancelText={confirmCancelBtnText}
        iconClass="bi bi-x-circle-fill"
        iconTone="danger"
        confirmVariant="danger"
        onClose={() => setCancelPaymentOpen(false)}
        onConfirm={() => {
          setCancelPaymentOpen(false);
          onCancelPayment?.();
        }}
      />
      <ConfirmModal
        open={markPaidOpen}
        body={confirmMarkPaidMessageText}
        confirmText={confirmMarkPaidCtaText}
        cancelText={confirmCancelBtnText}
        iconClass="bi bi-check-circle-fill"
        iconTone="success"
        onClose={() => setMarkPaidOpen(false)}
        onConfirm={() => {
          setMarkPaidOpen(false);
          onMarkPaidExternally?.();
        }}
      />

      {/* FX-13: result modal composes FeedbackModal (no hand-rolled third modal shell).
          staticBackdrop: the legacy result modal was `data-bs-backdrop="static"` with no corner X
          (rent-action-panel.tag:727) — one of the 4 non-dismissible sites DS-04 names. */}
      <FeedbackModal
        open={responded === 'accepted' || responded === 'rejected'}
        onClose={onDismissResult}
        staticBackdrop
        iconClass={responded === 'accepted' ? 'bi bi-check-circle-fill' : 'bi bi-x-circle-fill'}
        iconTone={responded === 'accepted' ? 'success' : 'danger'}
        title={responded === 'accepted' ? resultAcceptedTitleText : resultRejectedTitleText}
        body={
          responded === 'accepted' ? (
            <>
              <span className="d-block mb-2">{resultAcceptedContactText}</span>
              {copyChip(renterEmail ?? '', 'renter-email-result', copyEmailText, {
                mailto: true,
                small: false,
                chipClassName: 'mx-auto',
              })}
            </>
          ) : (
            resultRejectedBodyText
          )
        }
        ctaText={confirmUnderstandText}
      />
    </>
  );
}
