import type { ReactNode } from 'react';
import { useId } from 'react';
import { useTranslation } from 'react-i18next';
import { cx } from '../lib/cx';

export type ConfirmModalIconTone = 'success' | 'danger';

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
}: ConfirmModalProps) {
  const labelId = useId();
  const { t: tCommon } = useTranslation('common');

  if (!open) {
    return null;
  }

  return (
    <>
      <div
        className="modal fade show d-block"
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby={labelId}
      >
        <div className="modal-dialog modal-dialog-centered">
          <div className="modal-content border-0 shadow-lg rounded-4 position-relative">
            <button
              type="button"
              className="btn-close position-absolute modal-close-corner"
              aria-label={tCommon('common.close')}
              onClick={onClose}
            />

            <div className="px-4 pt-4 pb-0 text-center">
              <div
                className={cx(
                  'feedback-modal__icon',
                  'mb-3',
                  iconTone === 'danger'
                    ? 'feedback-modal__icon--danger'
                    : 'feedback-modal__icon--success',
                )}
              >
                <i
                  className={cx(
                    iconClass,
                    'feedback-modal__icon-glyph',
                    iconTone === 'danger' && 'feedback-modal__icon-glyph--danger',
                  )}
                />
              </div>
              <h5 className="fw-bold mb-0 feedback-modal__title" id={labelId}>
                {title}
              </h5>
            </div>

            <div className="px-4 pt-3 pb-2 text-center">
              <p className="feedback-modal__body">{body}</p>
            </div>

            <div className="d-flex justify-content-center gap-2 px-4 pb-4 pt-2">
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
                onClick={onConfirm}
              >
                {confirmText}
              </button>
            </div>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
