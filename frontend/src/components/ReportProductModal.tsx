// ReportProductModal — S-F1.3 (`04 V1 §3`). Markup 1:1 con `.report-modal*` de
// `products/detail.jsp` para el form; el paso de confirmación reusa `ConfirmModal`
// (mismo componente que ya estiliza el JSP para esa 2ª pantalla vía `feedback-modal__icon`).
//
// Flujo de 2 pasos, encadenado con estado interno (`step`): "Enviar reporte" (habilitado solo
// con un motivo elegido) pasa a `confirm` SIN disparar el POST; confirmar ahí llama `onConfirm`
// (el caller hace el POST real). Si `onConfirm` resuelve `false` (400 del server), vuelve a
// `form` para mostrar `reasonError`/`commentsError` sin perder lo tipeado. Cancelar en `confirm`
// también vuelve a `form` con el input intacto (nunca se resetea `reason`/`comments` salvo que
// el modal se cierre del todo).
import { useEffect, useId, useState } from 'react';
import { ConfirmModal } from './ConfirmModal';
import { Select } from './Select';
import type { SelectOption } from './Select';
import { TextInput } from './TextInput';

const COMMENTS_MAX_LENGTH = 1000;

export interface ReportProductModalProps {
  open: boolean;
  onClose: () => void;
  reasonOptions: SelectOption[];
  submitting?: boolean;
  reasonError?: string;
  commentsError?: string;
  /** Called only after the user confirms in the 2nd modal; resolve `false` to reopen the form with errors already set via props. */
  onConfirm: (data: { reason: string; comments: string }) => Promise<boolean>;

  title: string;
  intro: string;
  reasonLabel: string;
  reasonPlaceholder: string;
  commentsLabel: string;
  commentsPlaceholder: string;
  submitText: string;
  cancelText: string;
  confirmTitle: string;
  confirmBody: string;
  confirmConfirmText: string;
  confirmCancelText: string;
  closeLabel: string;
}

/** 2-step report flow: reason/comments form → confirmation modal → `onConfirm` only fires on the 2nd step's confirm. */
export function ReportProductModal({
  open,
  onClose,
  reasonOptions,
  submitting,
  reasonError,
  commentsError,
  onConfirm,
  title,
  intro,
  reasonLabel,
  reasonPlaceholder,
  commentsLabel,
  commentsPlaceholder,
  submitText,
  cancelText,
  confirmTitle,
  confirmBody,
  confirmConfirmText,
  confirmCancelText,
  closeLabel,
}: ReportProductModalProps) {
  const labelId = useId();
  const [step, setStep] = useState<'form' | 'confirm'>('form');
  const [reason, setReason] = useState('');
  const [comments, setComments] = useState('');

  useEffect(() => {
    if (!open) {
      setStep('form');
      setReason('');
      setComments('');
    }
  }, [open]);

  if (!open) {
    return null;
  }

  const handleGoToConfirm = () => {
    if (!reason) {
      return;
    }
    setStep('confirm');
  };

  const handleConfirm = async () => {
    const succeeded = await onConfirm({ reason, comments: comments.trim() });
    if (!succeeded) {
      setStep('form');
    }
  };

  if (step === 'confirm') {
    return (
      <ConfirmModal
        open
        onClose={() => setStep('form')}
        onConfirm={() => void handleConfirm()}
        title={confirmTitle}
        body={confirmBody}
        confirmText={confirmConfirmText}
        cancelText={confirmCancelText}
        iconClass="bi bi-flag-fill"
        iconTone="danger"
      />
    );
  }

  return (
    <>
      <div
        className="modal fade report-modal show d-block"
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby={labelId}
      >
        <div className="modal-dialog modal-dialog-centered report-modal__dialog">
          <div className="modal-content">
            <button
              type="button"
              className="btn-close position-absolute modal-close-corner"
              aria-label={closeLabel}
              onClick={onClose}
            />

            <div className="report-modal__body">
              <span className="report-modal__icon" aria-hidden="true">
                <i className="bi bi-flag-fill" />
              </span>
              <h5 className="report-modal__title" id={labelId}>
                {title}
              </h5>
              <p className="report-modal__intro">{intro}</p>

              <Select
                id="reportReason"
                label={reasonLabel}
                options={reasonOptions}
                placeholder={reasonPlaceholder}
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                required
                error={reasonError}
                className="mb-3"
              />

              <TextInput
                id="reportComments"
                label={commentsLabel}
                placeholder={commentsPlaceholder}
                textarea
                rows={4}
                maxLength={COMMENTS_MAX_LENGTH}
                value={comments}
                onChange={(e) => setComments(e.target.value)}
                error={commentsError}
              />
            </div>

            <div className="report-modal__footer">
              <button
                type="button"
                className="btn btn-custom btn-secondary-custom btn-md-custom"
                onClick={onClose}
              >
                {cancelText}
              </button>
              <button
                type="button"
                className="btn btn-custom btn-primary-custom btn-md-custom"
                disabled={!reason || submitting}
                onClick={handleGoToConfirm}
              >
                <i className="bi bi-send me-1" aria-hidden="true" />
                {submitText}
              </button>
            </div>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
