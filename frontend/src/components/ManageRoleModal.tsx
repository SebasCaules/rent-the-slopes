// ManageRoleModal — wrapper over `ConfirmModal` (DS-09, `TODO_design-system.md`).
// A single shell, two variants computed from `isAdmin` (grant vs revoke) — mirror of
// `manageRoleModal` in `admin/users.jsp`. `ConfirmModal.confirmVariant` supplies the
// grant=primary(cyan)/revoke=danger CTA color that forced this component to fork before.
import { ConfirmModal } from './ConfirmModal';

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
  const title = isAdmin ? revokeTitle : grantTitle;
  const body = isAdmin ? revokeBody : grantBody;
  const confirmText = isAdmin ? revokeConfirmText : grantConfirmText;

  return (
    <ConfirmModal
      open={open}
      onClose={onClose}
      onConfirm={onConfirm}
      title={title}
      iconClass={isAdmin ? 'bi bi-shield-slash-fill' : 'bi bi-shield-fill-check'}
      iconTone={isAdmin ? 'danger' : 'success'}
      confirmVariant={isAdmin ? 'danger' : 'primary'}
      confirmText={confirmText}
      cancelText={cancelText}
      submitting={submitting}
      body={
        <>
          {body}
          <br />
          <span className="admin-modal__email">{email}</span>
        </>
      }
    />
  );
}
