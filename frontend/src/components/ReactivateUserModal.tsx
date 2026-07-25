// ReactivateUserModal — NUEVO ad-hoc (S-F0.9, `04 V5 §1`), pero simple: sin campos
// propios, es una confirmación pura con la variante success + email pill. Se apoya en
// `ConfirmModal` (misma familia `.feedback-modal__*`) inyectando el email como `body`.
import { ConfirmModal } from './ConfirmModal';

export interface ReactivateUserModalProps {
  open: boolean;
  email: string;
  intro: string;
  title: string;
  confirmText: string;
  cancelText: string;
  onClose: () => void;
  onConfirm: () => void;
  submitting?: boolean;
}

export function ReactivateUserModal({
  open,
  email,
  intro,
  title,
  confirmText,
  cancelText,
  onClose,
  onConfirm,
}: ReactivateUserModalProps) {
  return (
    <ConfirmModal
      open={open}
      onClose={onClose}
      onConfirm={onConfirm}
      title={title}
      iconClass="bi bi-check-circle-fill"
      iconTone="success"
      confirmText={confirmText}
      cancelText={cancelText}
      body={
        <>
          {intro}
          <br />
          <span className="admin-modal__email">{email}</span>
        </>
      }
    />
  );
}
