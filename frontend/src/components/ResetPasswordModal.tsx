// ResetPasswordModal — NUEVO ad-hoc (S-F0.9, `04 V5 §1`). Mismo patrón que
// ReactivateUserModal: confirmación pura sobre `ConfirmModal`, variante success con
// icono de llave y el email pill inyectado en el body.
import { ConfirmModal } from './ConfirmModal';

export interface ResetPasswordModalProps {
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

export function ResetPasswordModal({
  open,
  email,
  intro,
  title,
  confirmText,
  cancelText,
  onClose,
  onConfirm,
}: ResetPasswordModalProps) {
  return (
    <ConfirmModal
      open={open}
      onClose={onClose}
      onConfirm={onConfirm}
      title={title}
      iconClass="bi bi-key-fill"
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
