// ForgotPasswordModal — NUEVO, no está en el port (`04 V2 §1`, paso S-F0.1). El modal
// "olvidé mi contraseña" de `auth/login.jsp` es un Bootstrap ad-hoc sin tag dedicado en
// el catálogo (a diferencia del resto de la pantalla, que reusa `FeedbackModal` para el
// resultado). Mismo esqueleto visual que `ConfirmModal`/`FeedbackModal`
// (`.feedback-modal__*`), pero con un `<form>` propio: `TextInput` de email + botones
// Cancelar/Enviar. El botón de envío replica el estado "enviando..." que la JSP hacía a
// mano vía `data-loading-text` — acá es directamente el `isPending` de la mutation del
// caller (`04 V2 §1` "paridad no obvia"). Texto por props (D-a); el caller (`LoginPage`)
// es dueño de la mutation y decide cuándo cerrar este modal y abrir el de éxito.
// S-F0.1 fix: valida el formato de email client-side (mismo `EMAIL_PATTERN`
// que el form principal de `LoginPage`, `@NotBlank @Email` — `04 §1.5`) antes
// de llamar `onSubmit`, y expone un `error` prop para que el caller refleje
// un 400 `ErrorDto{field:"email"}` del backend en el mismo input.
// `onEmailChange` avisa al caller que el usuario volvió a tocar el campo,
// para que pueda limpiar ese error de servidor (el estado del error de
// servidor vive en el padre — mismo patrón que `handleEmailChange` en
// `LoginPage`).
import { useId, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { cx } from '../lib/cx';
import { TextInput } from './TextInput';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

export interface ForgotPasswordModalProps {
  /** Controls visibility; when false the modal renders nothing. */
  open: boolean;
  /** Called by the corner X and the cancel button. */
  onClose: () => void;
  /** Called with the trimmed email on submit — only once it passes client-side validation. */
  onSubmit: (email: string) => void;
  /** Called on every keystroke of the email field, so the caller can clear a stale server-side field error. */
  onEmailChange?: () => void;
  /** Mirrors the caller's mutation `isPending` — swaps the submit label for `sendingLabel` and disables both buttons. */
  isPending: boolean;
  /** Server-side field error (mapped from a 400 `ErrorDto{field:"email"}`) — shown when there is no pending client-side validation error. */
  error?: string;
  title: string;
  description: string;
  emailLabel: string;
  submitLabel: string;
  sendingLabel: string;
  cancelLabel: string;
  /** aria-label of the corner close button. */
  closeLabel: string;
  /** `validation.required` message — shown when the field is submitted empty. */
  requiredLabel: string;
  /** `validation.emailInvalid` message — shown when the trimmed value fails `EMAIL_PATTERN`. */
  emailInvalidLabel: string;
  className?: string;
}

/** Ad-hoc "forgot password" modal: icon header, description, email field and cancel/submit actions over the `.feedback-modal__*` styles. */
export function ForgotPasswordModal({
  open,
  onClose,
  onSubmit,
  onEmailChange,
  isPending,
  error,
  title,
  description,
  emailLabel,
  submitLabel,
  sendingLabel,
  cancelLabel,
  closeLabel,
  requiredLabel,
  emailInvalidLabel,
  className,
}: ForgotPasswordModalProps) {
  const labelId = useId();
  const [email, setEmail] = useState('');
  const [formatError, setFormatError] = useState<string | undefined>(undefined);

  if (!open) {
    return null;
  }

  function handleEmailChange(event: ChangeEvent<HTMLInputElement | HTMLTextAreaElement>): void {
    setEmail(event.target.value);
    setFormatError(undefined);
    onEmailChange?.();
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    const trimmed = email.trim();
    if (!trimmed) {
      setFormatError(requiredLabel);
      return;
    }
    if (!EMAIL_PATTERN.test(trimmed)) {
      setFormatError(emailInvalidLabel);
      return;
    }
    setFormatError(undefined);
    onSubmit(trimmed);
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
          <div className={cx('modal-content border-0 shadow-lg rounded-4 position-relative', className)}>
            <button
              type="button"
              className="btn-close position-absolute modal-close-corner"
              aria-label={closeLabel}
              onClick={onClose}
              disabled={isPending}
            />

            {/* noValidate: same reasoning as LoginPage's own form — client-side
                validation is our own EMAIL_PATTERN + i18n message, not the
                browser's native (untranslated) constraint-validation tooltip
                for type="email". */}
            <form onSubmit={handleSubmit} className="forgot-password-form" noValidate>
              <div className="px-4 pt-4 pb-0 text-center">
                <div className="feedback-modal__icon feedback-modal__icon--success mb-3">
                  <i className="bi bi-shield-lock-fill feedback-modal__icon-glyph" aria-hidden="true" />
                </div>
                <h5 className="feedback-modal__title mb-0" id={labelId}>
                  {title}
                </h5>
              </div>

              <div className="px-4 pt-3 pb-2 text-center">
                <p className="feedback-modal__body mb-3">{description}</p>
                <div className="text-start">
                  <TextInput
                    id="forgot-email"
                    label={emailLabel}
                    type="email"
                    autoComplete="email"
                    value={email}
                    onChange={handleEmailChange}
                    error={formatError ?? error}
                    maxLength={255}
                    charCount={false}
                    disabled={isPending}
                  />
                </div>
              </div>

              <div className="d-flex justify-content-center gap-2 px-4 pb-4 pt-2">
                <button
                  type="button"
                  className="btn btn-custom btn-secondary-custom btn-md-custom px-4"
                  onClick={onClose}
                  disabled={isPending}
                >
                  {cancelLabel}
                </button>
                <button
                  type="submit"
                  className="btn btn-custom btn-primary-custom btn-md-custom px-4"
                  disabled={isPending}
                >
                  {isPending && (
                    <span className="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true" />
                  )}
                  {isPending ? sendingLabel : submitLabel}
                </button>
              </div>
            </form>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
