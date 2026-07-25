import { useState } from 'react';
import type { ReactNode } from 'react';
import { cx } from '../lib/cx';
import { Button } from './Button';
import { ConfirmModal } from './ConfirmModal';
import { ImageUpload } from './ImageUpload';
import { SelectedPickupSpot } from './SelectedPickupSpot';
import type { PickupSpot } from './SelectedPickupSpot';
import type { RentStatus } from './RentStatusBadge';

export type RentRole = 'provider' | 'renter';
/** Payment method effectively used from PAYMENT_PENDING onwards. */
export type RentPaymentMethod = 'CASH' | 'BANK_TRANSFER';
/** Snapshot of the methods offered when the rent was created. */
export type RentPaymentPreference = 'CASH' | 'BANK_TRANSFER' | 'BOTH';

/** Max size of the payment-proof upload (10 MB, mirrored server-side). */
const PROOF_MAX_BYTES = 10 * 1024 * 1024;

/** PDF viewer zoom bounds (same constants as rent-manage.js). */
const ZOOM_DEFAULT = 100;
const ZOOM_MIN = 50;
const ZOOM_MAX = 250;
const ZOOM_STEP = 25;

/** i18n Spanish defaults (messages.properties) for every string the tag resolved. */
const M = {
  actionInfo:
    'Si aceptás, coordína la entrega con el arrendatario por email. Si rechazás, se le avisará automáticamente.',
  actionReject: 'Rechazar',
  actionAccept: 'Aceptar reserva',
  actionIrreversible: 'Esta acción no puede deshacerse.',
  confirmAcceptMsg:
    '¿Confirmás que querés aceptar la reserva? El arrendatario recibirá un email de confirmación. Luego deberás contactarlo para coordinar la entrega.',
  confirmRejectMsg:
    '¿Confirmás que querés rechazar la solicitud? El arrendatario recibirá una notificación por email y puede buscar otras opciones.',
  ctaAccept: 'Aceptar reserva',
  ctaReject: 'Rechazar solicitud',
  confirmTitle: '¿Confirmar respuesta?',
  confirmCancelBtn: 'Cancelar',
  providerApprovedTitle: 'Reserva aceptada',
  providerApprovedBody: 'Esperando que el arrendatario confirme el pago.',
  providerApprovedBodyNoCbu: 'Esperando que el arrendatario coordine el pago con vos.',
  actionCancel: 'Cancelar reserva',
  confirmCancelMsg: '¿Estás seguro/a de que querés cancelar esta reserva?',
  confirmCancelCta: 'Sí, cancelar',
  rejectedTitle: 'Rechazaste esta reserva',
  rejectedBody:
    'El arrendatario fue notificado por email y puede buscar otras opciones en la plataforma.',
  providerPayPendingTitle: 'Pago informado',
  providerPayPendingBody: 'Revisá el comprobante adjunto y confirmá si acceptás el pago.',
  providerPayPendingBodyCash:
    'El arrendatario marcó la reserva como pagada por afuera (coordinada sin CBU).',
  providerPayPendingCashTitle: 'Pago coordinado por afuera',
  providerPayPendingCashBody:
    'No hay comprobante adjunto. Confirmá la aceptación solo si efectivamente recibiste el pago.',
  proofLabel: 'Comprobante de pago',
  proofOpenNewTab: 'Abrir en nueva pestaña',
  proofZoomIn: 'Aumentar zoom',
  proofZoomOut: 'Reducir zoom',
  actionCancelPayment: 'Cancelar pago',
  actionAcceptPayment: 'Aceptar pago',
  confirmCancelPaymentMsg: '¿Estás seguro/a de que querés cancelar el proceso de pago?',
  confirmCancelPaymentCta: 'Sí, cancelar pago',
  confirmAcceptPaymentMsg: '¿Confirmás que recibíste el pago?',
  confirmAcceptPaymentCta: 'Sí, confirmar pago',
  providerPayAcceptedTitle: 'Pago confirmado',
  providerPayAcceptedBody:
    'El pago fue confirmado. Coordiná con el arrendatario para entregarle el producto.',
  providerReturnPendingTitle: 'Devolución iniciada',
  providerReturnPendingBody:
    'El arrendatario indicó que devolvió el producto. Verificá la recepción y confirmala.',
  actionConfirmReturn: 'Confirmar devolución',
  confirmConfirmReturnMsg: '¿Confirmás que recibiste el producto de vuelta?',
  confirmConfirmReturnCta: 'Sí, lo recibí',
  acceptanceExpiredProviderTitle: 'No revisaste el pago a tiempo',
  acceptanceExpiredProviderBody:
    'El bloque empezó sin que confirmaras el pago, así que la reserva caducó automáticamente.',
  acceptanceExpiredRenterTitle: 'El proveedor no revisó el pago a tiempo',
  acceptanceExpiredRenterBody:
    'El bloque empezó sin que el proveedor confirmara tu pago, así que la reserva caducó automáticamente.',
  expiredTitle: 'Reserva caducada',
  expiredBody:
    'La reserva caducó porque el flujo (aceptación, pago o confirmación) no se completó antes del inicio del bloque.',
  cancelledTitle: 'Reserva cancelada',
  cancelledBody: 'Esta reserva fue cancelada.',
  // The JSP tag has no branch for RETURNED / RETURN_LATE: both fall through to
  // its terminal `otherwise`, so a completed rental shows "Reserva cancelada".
  // That is an app bug (rent-action-panel.tag:657-665); the DS port renders the
  // real end states instead — see .design-sync/NOTES.md.
  returnedTitle: 'Devolución confirmada',
  returnedProviderBody: 'Confirmaste la devolución del equipo. La reserva quedó completada.',
  returnedRenterBody: 'El proveedor confirmó la devolución del equipo. ¡Gracias por cuidarlo!',
  returnLateTitle: 'Devolución tardía',
  returnLateProviderBody:
    'El equipo se devolvió después de la fecha pactada. La reserva quedó completada.',
  returnLateRenterBody:
    'Registramos la devolución fuera de término. La reserva quedó completada.',
  renterPendingTitle: 'Tu solicitud está en revisión',
  renterPendingBody:
    'El proveedor revisará tu solicitud y te notificará cuando tome una decisión.',
  renterApprovedTitle: '¡Tu solicitud fue aceptada!',
  chooseTitle: '¿Cómo querés pagar?',
  chooseBankTransfer: 'Transferencia bancaria',
  chooseCash: 'Efectivo',
  renterApprovedBody: 'Para confirmar la reserva, adjuntá el comprobante de pago.',
  cbuLabel: 'CBU del proveedor',
  copyCbu: 'Copiar CBU',
  copyEmail: 'Copiar email',
  proofCta: 'Seleccioná un archivo',
  proofHint: 'PNG, JPG o PDF • máx. 10 MB',
  proofSizeError: 'El comprobante no puede superar los 10 MB.',
  previewAlt: 'Vista previa del comprobante',
  removeImageAria: 'Eliminar imagen',
  actionInitiatePayment: 'Confirmar pago',
  renterApprovedBodyCash:
    'Coordiná el pago en efectivo con el proveedor. Cuando reciba el pago, confirmará la reserva.',
  noCbuContact: 'Coordiná el pago con el proveedor por email.',
  actionMarkPaidExternal: 'Ya pagué',
  confirmMarkPaidMsg:
    'Solo marcá esta reserva como pagada si ya coordinaste el pago con el proveedor. El proveedor recibirá la notificación y deberá confirmar.',
  confirmMarkPaidCta: 'Marcar como pagada',
  renterRejectedTitle: 'Solicitud rechazada',
  renterRejectedBody:
    'El proveedor rechazó tu solicitud. Podés buscar otras opciones en la plataforma.',
  renterPayPendingTitle: 'Pago informado',
  renterPayPendingBody: 'El proveedor está revisando tu pago.',
  renterPayAcceptedTitle: 'Pago confirmado',
  renterPayAcceptedBodyReady:
    'El período de alquiler terminó. Cuando devolvás el producto al propietario, presioná el botón para iniciar la devolución.',
  renterPayAcceptedBodyWaiting: (date: string) =>
    `El pago fue confirmado. Coordiná con el propietario para recibir el producto. Vas a poder iniciar la devolución a partir del ${date}.`,
  actionInitiateReturn: 'Iniciar devolución',
  confirmInitiateReturnMsg: '¿Confirmás que devolviste el producto al proveedor?',
  confirmInitiateReturnCta: 'Sí, lo devolví',
  renterReturnPendingTitle: 'Devolución en proceso',
  renterReturnPendingBody: 'El proveedor debe confirmar que recibió el producto de vuelta.',
  reviewCta: 'Calificá el producto',
  resultAcceptedTitle: '¡Reserva aceptada!',
  resultAcceptedContact: 'El arrendatario fue notificado. Contactate para coordinar la entrega:',
  resultRejectedTitle: 'Solicitud rechazada',
  resultRejectedBody:
    'El arrendatario fue notificado por email y puede buscar otras opciones en la plataforma.',
  confirmUnderstand: 'Entendido',
};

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
  /** Renter terminal states: show the review CTA. */
  canReview?: boolean;
  /** Preformatted date the renter may initiate the return from (waiting body). */
  returnDueDateText?: string;
  canInitiateReturn?: boolean;
  /** Set after a provider POST /respond: opens the inline result modal. */
  responded?: 'accepted' | 'rejected';
  onAccept?: () => void;
  onReject?: () => void;
  onCancel?: () => void;
  onInitiateReturn?: () => void;
  onConfirmReturn?: () => void;
  onAcceptPayment?: () => void;
  onCancelPayment?: () => void;
  onMarkPaidExternally?: () => void;
  onChoosePaymentMethod?: (method: RentPaymentMethod) => void;
  /** Replaces the multipart POST /rents/{id}/initiate-payment (UPLOAD flow). */
  onUploadProof?: (file: File | null) => void;
  onReview?: () => void;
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
 * cancel/pay(upload-or-cash)/return flows — plus the seven confirmation modals
 * and the post-respond result modal. Callback props replace the JSP's hidden forms.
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
  canReview,
  returnDueDateText,
  canInitiateReturn,
  responded,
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
  onReview,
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
  const [resultDismissed, setResultDismissed] = useState(false);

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
    const done = () => {
      setCopiedKey(key);
      window.setTimeout(() => setCopiedKey((c) => (c === key ? null : c)), 1500);
    };
    if (typeof navigator !== 'undefined' && navigator.clipboard && window.isSecureContext) {
      navigator.clipboard.writeText(text).then(done, done);
    } else {
      done();
    }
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
      return;
    }
    if (file.size > PROOF_MAX_BYTES) {
      setProofFile(null);
      setProofSizeError(true);
      return;
    }
    setProofSizeError(false);
    setProofFile(file);
    if (file.type !== 'application/pdf') {
      setProofPreviewUrl(URL.createObjectURL(file));
    }
  };

  const clearProofPreview = () => {
    if (proofPreviewUrl) URL.revokeObjectURL(proofPreviewUrl);
    setProofPreviewUrl(null);
    setProofFile(null);
    setProofSizeError(false);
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
          alt={M.proofLabel}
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
              aria-label={M.proofZoomOut}
              title={M.proofZoomOut}
              disabled={pdfZoom != null && pdfZoom <= ZOOM_MIN}
              onClick={() => stepPdfZoom(-1)}
            >
              <i className="bi bi-dash-lg" aria-hidden="true" />
            </button>
            <button
              type="button"
              className="payment-proof-pdf-embed__zoom-btn"
              aria-label={M.proofZoomIn}
              title={M.proofZoomIn}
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
            title={M.proofOpenNewTab}
          >
            <i className="bi bi-box-arrow-up-right" aria-hidden="true" />
            <span>{M.proofOpenNewTab}</span>
          </a>
        </div>
        {pdfMode && (
          <iframe
            key={pdfVersion}
            src={pdfSrc(paymentProofImageUrl)}
            className="payment-proof-pdf-embed__viewer"
            title={M.proofLabel}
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
          <p className="text-center mb-3 manage-action__info">{M.actionInfo}</p>
          <div className="d-flex justify-content-center gap-3 mb-2">
            <Button
              id="btn-rechazar"
              text={M.actionReject}
              variant="danger-soft"
              className="px-4"
              onClick={() => setRespondAction('reject')}
            />
            <Button
              id="btn-aceptar"
              text={M.actionAccept}
              variant="primary"
              className="px-4"
              onClick={() => setRespondAction('accept')}
            />
          </div>
          <p className="text-center mb-0 manage-action__hint">{M.actionIrreversible}</p>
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
              title={M.providerApprovedTitle}
              body={
                paymentPreference === 'CASH' ? M.providerApprovedBodyNoCbu : M.providerApprovedBody
              }
            />
          </div>
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} />
          <div className="d-flex justify-content-center mt-3">
            <Button
              id="btn-cancel"
              text={M.actionCancel}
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
          title={M.rejectedTitle}
          body={M.rejectedBody}
        />
      );
    }
    if (status === 'PAYMENT_PENDING') {
      return (
        <>
          <p className="text-center fw-semibold mb-2">{M.providerPayPendingTitle}</p>
          <p className="text-center mb-3 manage-action__info">
            {paymentMethod === 'CASH' ? M.providerPayPendingBodyCash : M.providerPayPendingBody}
          </p>
          {paymentMethod === 'CASH' && (
            <StatusCard
              tone="approved"
              icon="bi bi-cash-coin"
              title={M.providerPayPendingCashTitle}
              body={M.providerPayPendingCashBody}
              className="mb-3"
            />
          )}
          {proofViewer}
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} />
          <div className="d-flex justify-content-center gap-3">
            <Button
              id="btn-cancel-payment"
              text={M.actionCancelPayment}
              variant="danger-soft"
              className="px-4"
              onClick={() => setCancelPaymentOpen(true)}
            />
            <Button
              id="btn-accept-payment"
              text={M.actionAcceptPayment}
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
            title={M.providerPayAcceptedTitle}
            body={M.providerPayAcceptedBody}
          />
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} />
        </>
      );
    }
    if (status === 'RETURN_PENDING') {
      return (
        <>
          <p className="text-center fw-semibold mb-2">{M.providerReturnPendingTitle}</p>
          <p className="text-center mb-3 manage-action__info">{M.providerReturnPendingBody}</p>
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} />
          <div className="d-flex justify-content-center gap-3">
            <Button
              id="btn-confirm-return"
              text={M.actionConfirmReturn}
              variant="primary"
              className="px-4"
              onClick={() => setConfirmReturnOpen(true)}
            />
          </div>
        </>
      );
    }
    // All other terminal states.
    if (status === 'PAYMENT_ACCEPTANCE_EXPIRED') {
      return (
        <StatusCard
          tone="rejected"
          icon="bi bi-clock-history"
          title={M.acceptanceExpiredProviderTitle}
          body={M.acceptanceExpiredProviderBody}
        />
      );
    }
    if (status === 'EXPIRED') {
      return (
        <StatusCard
          tone="rejected"
          icon="bi bi-clock-history"
          title={M.expiredTitle}
          body={M.expiredBody}
        />
      );
    }
    if (status === 'RETURNED') {
      return (
        <StatusCard
          tone="approved"
          icon="bi bi-check-circle-fill"
          title={M.returnedTitle}
          body={M.returnedProviderBody}
        />
      );
    }
    if (status === 'RETURN_LATE') {
      return (
        <StatusCard
          tone="approved"
          icon="bi bi-clock-history"
          title={M.returnLateTitle}
          body={M.returnLateProviderBody}
        />
      );
    }
    return (
      <StatusCard
        tone="rejected"
        icon="bi bi-x-circle-fill"
        title={M.cancelledTitle}
        body={M.cancelledBody}
      />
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
            title={M.renterPendingTitle}
            body={M.renterPendingBody}
          />
          <div className="d-flex justify-content-center mt-3">
            <Button
              id="btn-cancel"
              text={M.actionCancel}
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
          <p className="text-center fw-semibold mb-1">{M.renterApprovedTitle}</p>
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} />

          {ppBoth && (
            <>
              <p className="text-center mb-2 manage-action__info">{M.chooseTitle}</p>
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
                      onChoosePaymentMethod?.('BANK_TRANSFER');
                    }}
                  />
                  <label className="form-check-label" htmlFor="pm-choice-transfer">
                    {M.chooseBankTransfer}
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
                    {M.chooseCash}
                  </label>
                </div>
              </div>
            </>
          )}

          {/* ===== TRANSFER sub-block (bank transfer + proof upload) ===== */}
          {ppTransfer && (
            <div className={ppBoth && paymentChoice !== 'transfer' ? 'is-hidden' : undefined}>
              <p className="text-center mb-3 manage-action__info">{M.renterApprovedBody}</p>
              {providerCbu && (
                <div className="d-flex flex-column align-items-center mb-3">
                  <p className="text-muted small mb-1">{M.cbuLabel}</p>
                  {copyChip(providerCbu, 'cbu', M.copyCbu)}
                </div>
              )}
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  onUploadProof?.(proofFile);
                }}
              >
                <ImageUpload
                  id="payment-proof-upload"
                  title={M.proofLabel}
                  ctaText={M.proofCta}
                  hintText={M.proofHint}
                  accept="image/png,image/jpeg,application/pdf"
                  ctaNewLine
                  multiple={false}
                  summaryText={proofFile ? proofFile.name : undefined}
                  onFilesSelected={handleProofFiles}
                />
                <p
                  id="payment-proof-size-error"
                  className={cx('text-danger small mt-1', !proofSizeError && 'is-hidden')}
                >
                  {M.proofSizeError}
                </p>
                <div
                  id="payment-proof-preview-wrap"
                  className={cx('payment-proof-preview-wrap', !proofPreviewUrl && 'is-hidden')}
                >
                  <img
                    id="payment-proof-preview-img"
                    className="payment-proof-preview-img"
                    src={proofPreviewUrl ?? ''}
                    alt={M.previewAlt}
                  />
                  <button
                    type="button"
                    id="payment-proof-preview-del"
                    className="payment-proof-preview-del"
                    aria-label={M.removeImageAria}
                    onClick={clearProofPreview}
                  >
                    <i className="bi bi-x-lg" aria-hidden="true" />
                  </button>
                </div>
                <div className="d-flex justify-content-center mt-3">
                  <Button
                    id="btn-initiate-payment"
                    type="submit"
                    text={M.actionInitiatePayment}
                    variant="primary"
                    className="px-4"
                    disabled={!proofFile}
                  />
                </div>
              </form>
            </div>
          )}

          {/* ===== CASH sub-block (coordinate externally, declare as paid) ===== */}
          {ppCash && (
            <div className={ppBoth && paymentChoice !== 'cash' ? 'is-hidden' : undefined}>
              <p className="text-center mb-3 manage-action__info">{M.renterApprovedBodyCash}</p>
              <div className="d-flex flex-column align-items-center mb-3">
                <p className="text-muted small mb-1">{M.noCbuContact}</p>
                {copyChip(providerEmail ?? '', 'provider-email-cash', M.copyEmail, { mailto: true })}
              </div>
              <div className="d-flex justify-content-center mt-3">
                <Button
                  id="btn-mark-paid-external"
                  text={M.actionMarkPaidExternal}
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
              text={M.actionCancel}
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
          title={M.renterRejectedTitle}
          body={M.renterRejectedBody}
        />
      );
    }
    if (status === 'PAYMENT_PENDING') {
      return (
        <>
          <StatusCard
            tone="approved"
            icon="bi bi-hourglass-split"
            title={M.renterPayPendingTitle}
            body={M.renterPayPendingBody}
            className="mb-2"
          />
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} />
        </>
      );
    }
    if (status === 'PAYMENT_ACCEPTED') {
      return (
        <>
          <p className="text-center fw-semibold mb-1">{M.renterPayAcceptedTitle}</p>
          <p className="text-center mb-3 manage-action__info">
            {canInitiateReturn === true
              ? M.renterPayAcceptedBodyReady
              : M.renterPayAcceptedBodyWaiting(returnDueDateText ?? '')}
          </p>
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} />
          <div className="d-flex justify-content-center gap-3 mt-3">
            <Button
              id="btn-initiate-return"
              text={M.actionInitiateReturn}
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
            title={M.renterReturnPendingTitle}
            body={M.renterReturnPendingBody}
          />
          <SelectedPickupSpot selectedPickupSpot={selectedPickupSpot} />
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
          title={M.acceptanceExpiredRenterTitle}
          body={M.acceptanceExpiredRenterBody}
        />
      );
    } else if (status === 'EXPIRED') {
      terminalCard = (
        <StatusCard
          tone="rejected"
          icon="bi bi-clock-history"
          title={M.expiredTitle}
          body={M.expiredBody}
        />
      );
    } else if (status === 'RETURNED') {
      terminalCard = (
        <StatusCard
          tone="approved"
          icon="bi bi-check-circle-fill"
          title={M.returnedTitle}
          body={M.returnedRenterBody}
        />
      );
    } else if (status === 'RETURN_LATE') {
      terminalCard = (
        <StatusCard
          tone="approved"
          icon="bi bi-clock-history"
          title={M.returnLateTitle}
          body={M.returnLateRenterBody}
        />
      );
    } else {
      terminalCard = (
        <StatusCard
          tone="rejected"
          icon="bi bi-x-circle-fill"
          title={M.cancelledTitle}
          body={M.cancelledBody}
        />
      );
    }
    return (
      <div className="w-100">
        {terminalCard}
        {canReview && (
          <div className="d-flex justify-content-center">
            <Button text={M.reviewCta} variant="primary" className="mt-2" onClick={onReview} />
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
        body={M.confirmInitiateReturnMsg}
        confirmText={M.confirmInitiateReturnCta}
        cancelText={M.confirmCancelBtn}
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
        body={M.confirmConfirmReturnMsg}
        confirmText={M.confirmConfirmReturnCta}
        cancelText={M.confirmCancelBtn}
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
        title={M.confirmTitle}
        body={respondAction === 'accept' ? M.confirmAcceptMsg : M.confirmRejectMsg}
        confirmText={respondAction === 'accept' ? M.ctaAccept : M.ctaReject}
        cancelText={M.confirmCancelBtn}
        iconClass={respondAction === 'accept' ? 'bi bi-check-circle-fill' : 'bi bi-x-circle-fill'}
        iconTone={respondAction === 'accept' ? 'success' : 'danger'}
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
        body={M.confirmCancelMsg}
        confirmText={M.confirmCancelCta}
        cancelText={M.confirmCancelBtn}
        iconClass="bi bi-exclamation-circle-fill"
        iconTone="danger"
        onClose={() => setCancelOpen(false)}
        onConfirm={() => {
          setCancelOpen(false);
          onCancel?.();
        }}
      />
      <ConfirmModal
        open={acceptPaymentOpen}
        body={M.confirmAcceptPaymentMsg}
        confirmText={M.confirmAcceptPaymentCta}
        cancelText={M.confirmCancelBtn}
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
        body={M.confirmCancelPaymentMsg}
        confirmText={M.confirmCancelPaymentCta}
        cancelText={M.confirmCancelBtn}
        iconClass="bi bi-x-circle-fill"
        iconTone="danger"
        onClose={() => setCancelPaymentOpen(false)}
        onConfirm={() => {
          setCancelPaymentOpen(false);
          onCancelPayment?.();
        }}
      />
      <ConfirmModal
        open={markPaidOpen}
        body={M.confirmMarkPaidMsg}
        confirmText={M.confirmMarkPaidCta}
        cancelText={M.confirmCancelBtn}
        iconClass="bi bi-check-circle-fill"
        iconTone="success"
        onClose={() => setMarkPaidOpen(false)}
        onConfirm={() => {
          setMarkPaidOpen(false);
          onMarkPaidExternally?.();
        }}
      />

      {/* Result modal after approve/reject (static backdrop: only "Entendido" closes it). */}
      {(responded === 'accepted' || responded === 'rejected') && !resultDismissed && (
        <>
          <div
            className="modal fade show d-block"
            id="rent-result-modal"
            tabIndex={-1}
            role="dialog"
            aria-modal="true"
            aria-labelledby="rent-result-modal-label"
          >
            <div className="modal-dialog modal-dialog-centered">
              <div className="modal-content border-0 shadow-lg rounded-4 position-relative">
                {responded === 'accepted' ? (
                  <>
                    <div className="px-4 pt-4 pb-0 text-center">
                      <div className="feedback-modal__icon feedback-modal__icon--success mb-3">
                        <i className="bi bi-check-circle-fill feedback-modal__icon-glyph" />
                      </div>
                      <h5 className="fw-bold mb-0 feedback-modal__title" id="rent-result-modal-label">
                        {M.resultAcceptedTitle}
                      </h5>
                    </div>
                    <div className="px-4 pt-3 pb-2 text-center">
                      <p className="feedback-modal__body feedback-modal__body--gap">
                        {M.resultAcceptedContact}
                      </p>
                      {copyChip(renterEmail ?? '', 'renter-email-result', M.copyEmail, {
                        mailto: true,
                        small: false,
                        chipClassName: 'mx-auto',
                      })}
                    </div>
                  </>
                ) : (
                  <>
                    <div className="px-4 pt-4 pb-0 text-center">
                      <div className="feedback-modal__icon feedback-modal__icon--danger mb-3">
                        <i className="bi bi-x-circle-fill feedback-modal__icon-glyph feedback-modal__icon-glyph--danger" />
                      </div>
                      <h5 className="fw-bold mb-0 feedback-modal__title" id="rent-result-modal-label">
                        {M.resultRejectedTitle}
                      </h5>
                    </div>
                    <div className="px-4 pt-3 pb-2 text-center">
                      <p className="feedback-modal__body">{M.resultRejectedBody}</p>
                    </div>
                  </>
                )}
                <div className="d-flex justify-content-center px-4 pb-4 pt-2">
                  <button
                    type="button"
                    className="btn btn-custom btn-primary-custom btn-md-custom"
                    onClick={() => setResultDismissed(true)}
                  >
                    {M.confirmUnderstand}
                  </button>
                </div>
              </div>
            </div>
          </div>
          <div className="modal-backdrop fade show" />
        </>
      )}
    </>
  );
}
