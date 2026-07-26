// ReportProductModal — S-F1.3 (`04 V1 §3`), shell migrated to the shared `Modal` at DS-03
// (`0_Plans/audits/design-system/TODO_design-system.md`). `variant="feedback"` — same family as
// `ConfirmModal`/`FeedbackModal` (icon + title + centered footer); its own `report-modal`/
// `report-modal__dialog` classes ride on `className`/`dialogClassName`. `contentBaseClassName=""`
// clears the variant's `border-0 shadow-lg rounded-4` defaults (Bootstrap utilities that ship
// with `!important`, unbeatable by a plain compound selector) so `.report-modal__dialog
// .modal-content` in `admin.css` owns the border/shadow outright, with no `!important` needed on
// either side.
// `bodyClassName="text-start"` cancels the variant's centered body wrapper for the form fields
// (Select/TextInput must stay left-aligned, not the confirmation-style centered prose).
//
// Flujo de 2 pasos, encadenado con estado interno (`step`): "Enviar reporte" (habilitado solo
// con un motivo elegido) pasa a `confirm` SIN disparar el POST; confirmar ahí llama `onConfirm`
// (el caller hace el POST real). Si `onConfirm` resuelve `false` (400 del server), vuelve a
// `form` para mostrar `reasonError`/`commentsError` sin perder lo tipeado. Cancelar en `confirm`
// también vuelve a `form` con el input intacto (nunca se resetea `reason`/`comments` salvo que
// el modal se cierre del todo). `ConfirmModal` ya delega en `Modal` — no se toca acá.
import { useEffect, useState } from 'react';
import { ConfirmModal } from './ConfirmModal';
import { Modal } from './Modal';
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
        open={open}
        onClose={() => setStep('form')}
        onConfirm={() => void handleConfirm()}
        title={confirmTitle}
        body={confirmBody}
        confirmText={confirmConfirmText}
        cancelText={confirmCancelText}
        iconClass="bi bi-flag-fill"
        iconTone="danger"
        confirmVariant="danger"
      />
    );
  }

  return (
    <Modal
      open={open}
      onClose={onClose}
      variant="feedback"
      className="report-modal"
      dialogClassName="report-modal__dialog"
      contentBaseClassName=""
      icon={{ className: 'bi bi-flag-fill', tone: 'danger' }}
      title={title}
      closeLabel={closeLabel}
      bodyClassName="text-start"
      footerClassName="gap-2"
      footer={
        <>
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
        </>
      }
    >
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
    </Modal>
  );
}
