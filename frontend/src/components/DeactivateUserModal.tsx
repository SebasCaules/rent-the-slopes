// DeactivateUserModal — NUEVO ad-hoc (S-F0.9, `04 V5 §1`). Variante de la familia
// `.feedback-modal__*` con un form embebido: icono + título centrados, email pill, y
// un textarea de motivo OPCIONAL (`reason` ≤500, D-24) con char-counter — mirror de
// `deactivateUserModal` en `admin/users.jsp` (`.admin-modal__*`).
import { useId } from 'react';
import { cx } from '../lib/cx';

export interface DeactivateUserModalProps {
  open: boolean;
  email: string;
  reason: string;
  onReasonChange: (value: string) => void;
  onClose: () => void;
  onConfirm: () => void;
  submitting?: boolean;
  /** Field-level error mapped from a 400 `ErrorDto{field:"reason"}`. */
  error?: string | null;
  title: string;
  intro: string;
  reasonLabel: string;
  reasonOptional: string;
  reasonPlaceholder: string;
  reasonHelp: string;
  charCountSuffix: string;
  confirmText: string;
  cancelText: string;
}

const REASON_MAX_LENGTH = 500;

export function DeactivateUserModal({
  open,
  email,
  reason,
  onReasonChange,
  onClose,
  onConfirm,
  submitting,
  error,
  title,
  intro,
  reasonLabel,
  reasonOptional,
  reasonPlaceholder,
  reasonHelp,
  charCountSuffix,
  confirmText,
  cancelText,
}: DeactivateUserModalProps) {
  const labelId = useId();
  const fieldId = useId();

  if (!open) {
    return null;
  }

  const ratio = reason.length / REASON_MAX_LENGTH;
  const wrapStateClass = cx(ratio >= 0.85 && ratio < 1 && 'is-near-limit', ratio >= 1 && 'is-at-limit');

  return (
    <>
      <div className="modal fade show d-block" tabIndex={-1} role="dialog" aria-modal="true" aria-labelledby={labelId}>
        <div className="modal-dialog modal-dialog-centered">
          <form
            className="modal-content border-0 shadow-lg rounded-4 position-relative m-0"
            onSubmit={(event) => {
              event.preventDefault();
              onConfirm();
            }}
          >
            <button
              type="button"
              className="btn-close position-absolute modal-close-corner"
              aria-label={cancelText}
              onClick={onClose}
            />

            <div className="px-4 pt-4 pb-0 text-center">
              <div className="feedback-modal__icon feedback-modal__icon--danger mb-3">
                <i
                  className="bi bi-slash-circle-fill feedback-modal__icon-glyph feedback-modal__icon-glyph--danger"
                  aria-hidden="true"
                />
              </div>
              <h5 className="fw-bold mb-0 feedback-modal__title" id={labelId}>
                {title}
              </h5>
            </div>

            <div className="px-4 pt-3 pb-1 text-center">
              <p className="feedback-modal__body mb-2">{intro}</p>
              <span className="admin-modal__email">{email}</span>
            </div>

            <div className="px-4 pt-3 pb-2">
              <div className="admin-modal__field">
                <label htmlFor={fieldId} className="admin-modal__label">
                  {reasonLabel}
                  <span className="admin-modal__label-optional">{reasonOptional}</span>
                </label>
                <div className={cx('admin-modal__editor', wrapStateClass)}>
                  <textarea
                    id={fieldId}
                    className="admin-modal__textarea"
                    rows={3}
                    maxLength={REASON_MAX_LENGTH}
                    placeholder={reasonPlaceholder}
                    value={reason}
                    onChange={(event) => onReasonChange(event.target.value)}
                  />
                  <span className="admin-modal__char-count" aria-live="polite">
                    <span>{reason.length}</span>/<span>{REASON_MAX_LENGTH}</span>
                    <span className="admin-modal__char-suffix">{charCountSuffix}</span>
                  </span>
                </div>
                <p className="admin-modal__help">
                  <i className="bi bi-info-circle" aria-hidden="true" />
                  {reasonHelp}
                </p>
                {error ? <p className="admin-modal__error">{error}</p> : null}
              </div>
            </div>

            <div className="d-flex justify-content-center gap-2 px-4 pb-4 pt-2">
              <button type="button" className="btn btn-custom btn-secondary-custom btn-md-custom" onClick={onClose}>
                {cancelText}
              </button>
              <button type="submit" className="btn btn-custom btn-danger-custom btn-md-custom" disabled={submitting}>
                {confirmText}
              </button>
            </div>
          </form>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
