// DeactivateUserModal — wrapper over `ConfirmModal` (DS-09, `TODO_design-system.md`).
// Variant of the `.feedback-modal__*` family with a form embedded as `body`: icon +
// title come from ConfirmModal (danger variant), and the email pill + optional reason
// textarea (`reason` ≤500, D-24) with char-counter are injected as body content — mirror
// of `deactivateUserModal` in `admin/users.jsp` (`.admin-modal__*`).
import { useId } from 'react';
import { cx } from '../lib/cx';
import { ConfirmModal } from './ConfirmModal';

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
  const fieldId = useId();

  const ratio = reason.length / REASON_MAX_LENGTH;
  const wrapStateClass = cx(ratio >= 0.85 && ratio < 1 && 'is-near-limit', ratio >= 1 && 'is-at-limit');

  return (
    <ConfirmModal
      open={open}
      onClose={onClose}
      onConfirm={onConfirm}
      title={title}
      iconClass="bi bi-slash-circle-fill"
      iconTone="danger"
      confirmVariant="danger"
      confirmText={confirmText}
      cancelText={cancelText}
      submitting={submitting}
      body={
        <>
          {intro}
          <br />
          <span className="admin-modal__email">{email}</span>
          <div className="admin-modal__field text-start mt-3">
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
        </>
      }
    />
  );
}
