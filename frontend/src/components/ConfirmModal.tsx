import type { ReactNode } from 'react';
import { useTranslation } from 'react-i18next';
import { cx } from '../lib/cx';
import { Modal } from './Modal';

export type ConfirmModalIconTone = 'success' | 'danger';
export type ConfirmModalConfirmVariant = 'primary' | 'danger';

export interface ConfirmModalProps {
  /** Controls visibility; when false the modal renders nothing. */
  open: boolean;
  /** Called by the corner X and the cancel button. */
  onClose?: () => void;
  /** Called by the confirm button. */
  onConfirm?: () => void;
  /** Heading; defaults to the i18n default "¿Confirmar acción?". */
  title?: string;
  /** Body content (the JSP injected this text via JS at open time). */
  body?: ReactNode;
  /** Confirm button label; defaults to "Confirmar". */
  confirmText?: string;
  /** Cancel button label; defaults to "Cancelar". */
  cancelText?: string;
  /** Full icon glyph classes (e.g. "bi bi-check-circle-fill") — the JSP set this via JS at open time. */
  iconClass?: string;
  /** Tints the icon circle (and glyph when danger); the wiring JS always applied success unless danger. */
  iconTone?: ConfirmModalIconTone;
  /**
   * Confirm button color. Destructive actions (delete, deactivate, revoke) use 'danger';
   * everything else stays the default 'primary' (cyan). Rule of thumb: if the call-site
   * would set `iconTone="danger"`, it should also set `confirmVariant="danger"`.
   */
  confirmVariant?: ConfirmModalConfirmVariant;
  /** Disables both the cancel and confirm buttons while a mutation is in flight. */
  submitting?: boolean;
}

/** Generic confirmation modal: tinted icon circle, title, body and cancel/confirm buttons over the feedback-modal styles. */
export function ConfirmModal({
  open,
  onClose,
  onConfirm,
  title = '¿Confirmar acción?',
  body,
  confirmText = 'Confirmar',
  cancelText = 'Cancelar',
  iconClass,
  iconTone = 'success',
  confirmVariant = 'primary',
  submitting = false,
}: ConfirmModalProps) {
  const { t: tCommon } = useTranslation('common');
  const closeLabel = tCommon('common.close');
  const handleClose = onClose ?? (() => {});

  return (
    <Modal
      open={open}
      onClose={handleClose}
      variant="feedback"
      icon={{ className: iconClass ?? '', tone: iconTone }}
      title={title}
      closeLabel={closeLabel}
      titleClassName="fw-bold mb-0"
      footerClassName="gap-2"
      footer={
        <>
          <button
            type="button"
            className="btn btn-custom btn-secondary-custom btn-md-custom"
            onClick={handleClose}
            disabled={submitting}
          >
            {cancelText}
          </button>
          <button
            type="button"
            className={cx(
              'btn btn-custom btn-md-custom',
              confirmVariant === 'danger' ? 'btn-danger-custom' : 'btn-primary-custom',
            )}
            onClick={onConfirm}
            disabled={submitting}
          >
            {confirmText}
          </button>
        </>
      }
    >
      {body}
    </Modal>
  );
}
