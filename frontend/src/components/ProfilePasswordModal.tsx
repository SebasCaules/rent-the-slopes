// ProfilePasswordModal — ad-hoc para `/profile` (S-F0.6, `04 V2 §6`). 3 `TextInput`
// (current/new/confirm), validación cliente espejo de `ChangePasswordForm`
// (`@NotBlank`, `@Size(min=8,max=100)`, `@NewPasswordMatch`) antes de pegarle al
// server; los errores 400 del server (por `field`) los pasa el caller.
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { TextInput } from './TextInput';

const MIN_LENGTH = 8;
const MAX_LENGTH = 100;

export interface ProfilePasswordModalProps {
  open: boolean;
  onClose: () => void;
  /** Resolves once the mutation settles — never rejects (the caller owns error handling). */
  onSubmit: (currentPassword: string, newPassword: string) => Promise<boolean>;
  submitting: boolean;
  serverErrors?: { currentPassword?: string; newPassword?: string; confirmPassword?: string };
}

export function ProfilePasswordModal({
  open,
  onClose,
  onSubmit,
  submitting,
  serverErrors,
}: ProfilePasswordModalProps) {
  const { t } = useTranslation('profile');
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [clientErrors, setClientErrors] = useState<Record<string, string>>({});

  useEffect(() => {
    if (!open) {
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      setClientErrors({});
    }
  }, [open]);

  if (!open) {
    return null;
  }

  function validate(): Record<string, string> {
    const errors: Record<string, string> = {};
    if (!currentPassword.trim()) {
      errors.currentPassword = t('password.currentRequired');
    }
    if (!newPassword.trim()) {
      errors.newPassword = t('password.newRequired');
    } else if (newPassword.length < MIN_LENGTH || newPassword.length > MAX_LENGTH) {
      errors.newPassword = t('password.newSize', { min: MIN_LENGTH, max: MAX_LENGTH });
    }
    if (!confirmPassword.trim()) {
      errors.confirmPassword = t('password.confirmRequired');
    } else if (newPassword && confirmPassword !== newPassword) {
      errors.confirmPassword = t('password.mismatch');
    }
    return errors;
  }

  async function handleSubmit(): Promise<void> {
    const errors = validate();
    setClientErrors(errors);
    if (Object.keys(errors).length > 0) {
      return;
    }
    const ok = await onSubmit(currentPassword, newPassword);
    if (ok) {
      setCurrentPassword('');
      setNewPassword('');
      setConfirmPassword('');
      onClose();
    }
  }

  const currentError = serverErrors?.currentPassword ?? clientErrors.currentPassword;
  const newError = serverErrors?.newPassword ?? clientErrors.newPassword;
  const confirmError = serverErrors?.confirmPassword ?? clientErrors.confirmPassword;

  return (
    <>
      <div className="modal fade profile-modal show d-block" tabIndex={-1} role="dialog" aria-modal="true">
        <div className="modal-dialog modal-dialog-centered">
          <div className="modal-content border-0 shadow-lg rounded-4">
            <div className="modal-header border-0 pb-0">
              <h5 className="modal-title">{t('password.modalTitle')}</h5>
              <button
                type="button"
                className="btn-close"
                aria-label={t('modal.close')}
                onClick={onClose}
              />
            </div>
            <div className="modal-body">
              <TextInput
                id="profile-cpw-current"
                label={t('password.current')}
                type="password"
                autoComplete="current-password"
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
                error={currentError}
                passwordShowLabel={t('password.show')}
                passwordHideLabel={t('password.hide')}
              />
              <TextInput
                id="profile-cpw-new"
                label={t('password.new')}
                type="password"
                autoComplete="new-password"
                maxLength={MAX_LENGTH}
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                error={newError}
                passwordRules
                ruleMinLabel={t('password.rulesMin')}
                passwordShowLabel={t('password.show')}
                passwordHideLabel={t('password.hide')}
              />
              <TextInput
                id="profile-cpw-confirm"
                label={t('password.confirm')}
                type="password"
                autoComplete="new-password"
                maxLength={MAX_LENGTH}
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                error={confirmError}
                matchValue={newPassword}
                ruleMatchLabel={t('password.rulesMatch')}
                passwordShowLabel={t('password.show')}
                passwordHideLabel={t('password.hide')}
              />
            </div>
            <div className="modal-footer border-0">
              <button
                type="button"
                className="btn btn-custom btn-secondary-custom btn-md-custom"
                onClick={onClose}
              >
                {t('modal.cancel')}
              </button>
              <button
                type="button"
                className="btn btn-custom btn-primary-custom btn-md-custom"
                disabled={submitting}
                onClick={() => void handleSubmit()}
              >
                {t('modal.save')}
              </button>
            </div>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
