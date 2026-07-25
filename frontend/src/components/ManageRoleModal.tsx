// ManageRoleModal — NUEVO ad-hoc (S-F0.9, `04 V5 §1`). Variante de la familia visual
// `.feedback-modal__*` con un form embebido (no una instancia literal de ConfirmModal:
// necesita el botón de confirmar con color condicional grant=cyan/revoke=danger, algo
// que ConfirmModal no expone). Un solo shell, dos variantes computadas desde `isAdmin`
// (grant vs revoke) — mirror de `manageRoleModal` en `admin/users.jsp`.
import { useId } from 'react';
import { cx } from '../lib/cx';

export interface ManageRoleModalProps {
  open: boolean;
  email: string;
  /** Current role of the target user — determines the grant vs revoke variant. */
  isAdmin: boolean;
  onClose: () => void;
  onConfirm: () => void;
  submitting?: boolean;
  cancelText: string;
  grantTitle: string;
  revokeTitle: string;
  grantBody: string;
  revokeBody: string;
  grantConfirmText: string;
  revokeConfirmText: string;
}

export function ManageRoleModal({
  open,
  email,
  isAdmin,
  onClose,
  onConfirm,
  submitting,
  cancelText,
  grantTitle,
  revokeTitle,
  grantBody,
  revokeBody,
  grantConfirmText,
  revokeConfirmText,
}: ManageRoleModalProps) {
  const labelId = useId();

  if (!open) {
    return null;
  }

  const title = isAdmin ? revokeTitle : grantTitle;
  const body = isAdmin ? revokeBody : grantBody;
  const confirmText = isAdmin ? revokeConfirmText : grantConfirmText;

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
              <div
                className={cx(
                  'feedback-modal__icon mb-3',
                  isAdmin ? 'feedback-modal__icon--danger' : 'feedback-modal__icon--success',
                )}
              >
                <i
                  className={cx(
                    'bi',
                    isAdmin ? 'bi-shield-slash-fill' : 'bi-shield-fill-check',
                    'feedback-modal__icon-glyph',
                    isAdmin && 'feedback-modal__icon-glyph--danger',
                  )}
                  aria-hidden="true"
                />
              </div>
              <h5 className="fw-bold mb-0 feedback-modal__title" id={labelId}>
                {title}
              </h5>
            </div>

            <div className="px-4 pt-3 pb-1 text-center">
              <p className="feedback-modal__body mb-2">{body}</p>
              <span className="admin-modal__email">{email}</span>
            </div>

            <div className="d-flex justify-content-center gap-2 px-4 pb-4 pt-3">
              <button type="button" className="btn btn-custom btn-secondary-custom btn-md-custom" onClick={onClose}>
                {cancelText}
              </button>
              <button
                type="submit"
                className={cx('btn btn-custom btn-md-custom', isAdmin ? 'btn-danger-custom' : 'btn-primary-custom')}
                disabled={submitting}
              >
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
