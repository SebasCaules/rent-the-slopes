// Registro — S-F0.2 (`04 V2 §2`, `05 §S-F0.2`). Reemplaza el stub
// `routes/RegisterPage.tsx` de S-D.4 (mecánica mínima); ESTE archivo vive en
// `routes/auth/` y es el que el orquestador conecta en `App.tsx` — no se toca
// el stub viejo acá (limpieza del orquestador, `06 §protocolo`).
//
// Espejo de `webapp/.../views/auth/register.jsp` + `LoginController`
// (`registerForm`/`register`/`showRegister`) traducido a REST stateless
// (`POST /users`, `04 §2 D-07` / `01 §4.3`):
//
//   - `201 Created` sin `adminInviteToken` → la cuenta requiere verificación
//     de email en el flujo MVC (`RegistrationOutcome.requiresVerification()`
//     = `!user.isVerified()`, siempre true para un registro nuevo — ver
//     `UserServiceImpl.completeRegistration`). Paridad exacta con
//     `redirect:/verify-email/sent?email=...`: se navega a la ruta dedicada
//     `/verify-email/sent` (pantalla 4, `04 V2 §4`, `routes/auth/VerifyEmailSentPage.tsx`)
//     en vez de duplicar ese estado acá.
//   - `201 Created` CON `adminInviteToken` → en MVC este es el único caso
//     donde `requiresVerification()` da false (`acceptAdminInviteByToken`
//     llama `markVerified` antes de terminar) y el controller hace
//     `AuthSupport.autoLogin` + redirect a `next`/`/`. Acá el equivalente
//     stateless es loguear con `login(email, password, false)` (mismo
//     mecanismo Basic de `POST /auth`) e navegar a `next`/`/`. **Asumido —
//     no hay Ola 0 real corriendo para confirmarlo** (nota del runbook,
//     `05 §S-F0.2` "Si falla"); el backend real podría en cambio devolver
//     los tokens directo en los headers del 201 (como hace `POST /auth`) —
//     confirmar contra Ola 0 real antes de dar esto por definitivo.
//   - `409 {errorCode:"IDENTITY_CONFLICT", ...}` → abre `IdentityConflictModal`.
//   - `410 Gone` → invite token inválido/consumido/expirado → reemplaza el
//     form por el estado "invitación inválida" (paridad con
//     `admin-invite-invalid.jsp`).
//   - `400 ErrorDto[]` → mapeado a los 5 inputs por `field`.
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { isAxiosError } from 'axios';
import { useAuth } from '../../auth/AuthContext';
import { AuthNavbar } from '../../components/AuthNavbar';
import { Button } from '../../components/Button';
import { H2 } from '../../components/H2';
import { TextInput } from '../../components/TextInput';
import { TokenInvalidState } from '../../components/TokenInvalidState';
import { IdentityConflictModal } from '../../components/IdentityConflictModal';
import type { IdentityConflictBody, IdentityChoiceValue, RegisterRequestBody } from '../../api/queries/register';
import { extractFieldErrors, isIdentityConflictBody, useRegisterMutation } from '../../api/queries/register';
import { useDocumentTitle } from '../useDocumentTitle';

const NAME_MAX_LENGTH = 80;
const EMAIL_MAX_LENGTH = 255;
const PASSWORD_MIN_LENGTH = 8;
const PASSWORD_MAX_LENGTH = 100;
// Bean Validation @Email en el backend acepta cualquier formato razonable de email;
// este regex es solo un espejo liviano client-side, la fuente de verdad sigue siendo el backend.
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

interface RegisterFormValues {
  name: string;
  surname: string;
  email: string;
  password: string;
  confirmPassword: string;
}

const EMPTY_VALUES: RegisterFormValues = {
  name: '',
  surname: '',
  email: '',
  password: '',
  confirmPassword: '',
};

function validateClientSide(values: RegisterFormValues, t: (key: string, options?: Record<string, unknown>) => string): Record<string, string> {
  const errors: Record<string, string> = {};

  if (!values.name.trim()) {
    errors.name = t('validation.notBlank');
  } else if (values.name.length > NAME_MAX_LENGTH) {
    errors.name = t('validation.size', { min: 0, max: NAME_MAX_LENGTH });
  }

  if (!values.surname.trim()) {
    errors.surname = t('validation.notBlank');
  } else if (values.surname.length > NAME_MAX_LENGTH) {
    errors.surname = t('validation.size', { min: 0, max: NAME_MAX_LENGTH });
  }

  const trimmedEmail = values.email.trim();
  if (!trimmedEmail) {
    errors.email = t('validation.notBlank');
  } else if (trimmedEmail.length > EMAIL_MAX_LENGTH || !EMAIL_PATTERN.test(trimmedEmail)) {
    errors.email = t('validation.email');
  }

  if (!values.password) {
    errors.password = t('validation.notBlank');
  } else if (values.password.length < PASSWORD_MIN_LENGTH || values.password.length > PASSWORD_MAX_LENGTH) {
    errors.password = t('validation.size', { min: PASSWORD_MIN_LENGTH, max: PASSWORD_MAX_LENGTH });
  }

  if (!values.confirmPassword) {
    errors.confirmPassword = t('validation.notBlank');
  } else if (values.confirmPassword !== values.password) {
    errors.confirmPassword = t('validation.passwordMismatch');
  }

  return errors;
}

export function RegisterPage() {
  useDocumentTitle('register.title');
  const { t } = useTranslation('register');
  const { isAuthenticated, login } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  // Estado-en-URL de solo lectura al montar (`04 V2 §2`) — no se resincroniza con la interacción.
  const [next] = useState(() => searchParams.get('next'));
  const [emailParam] = useState(() => searchParams.get('email'));
  const [adminInviteToken] = useState(() => searchParams.get('token'));
  const hasInviteToken = Boolean(adminInviteToken);

  const [values, setValues] = useState<RegisterFormValues>(() => ({
    ...EMPTY_VALUES,
    email: emailParam ?? '',
  }));
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [conflict, setConflict] = useState<IdentityConflictBody | null>(null);
  const [inviteInvalid, setInviteInvalid] = useState(false);
  // Payload del último intento — reusado por el modal de conflicto para reintentar con `identityChoice`.
  const [lastPayload, setLastPayload] = useState<RegisterRequestBody | null>(null);

  const registerMutation = useRegisterMutation();

  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  function updateField(field: keyof RegisterFormValues, value: string): void {
    setValues((current) => ({ ...current, [field]: value }));
    setFieldErrors((current) => {
      if (!(field in current)) {
        return current;
      }
      const updated = { ...current };
      delete updated[field];
      return updated;
    });
  }

  async function submitRegistration(payload: RegisterRequestBody): Promise<void> {
    setLastPayload(payload);
    setSubmitError(null);
    try {
      await registerMutation.mutateAsync(payload);

      if (hasInviteToken) {
        // Admin-invite completion: el backend ya marcó al usuario como verificado
        // (`markVerified`) — logueamos con la misma password recién enviada.
        await login(payload.email, payload.password, false);
        navigate(next ?? '/', { replace: true });
        return;
      }

      // Paridad con `redirect:/verify-email/sent?email=...` — la pantalla dedicada
      // (`VerifyEmailSentPage`, pantalla 4) ya cubre el estado "revisá tu casilla" + reenvío.
      navigate(`/verify-email/sent?email=${encodeURIComponent(payload.email)}`, { replace: true });
    } catch (error) {
      if (isAxiosError(error)) {
        const status = error.response?.status;
        const data = error.response?.data;

        if (status === 400) {
          setFieldErrors(extractFieldErrors(data));
          return;
        }
        if (status === 409 && isIdentityConflictBody(data)) {
          setConflict(data);
          return;
        }
        if (status === 410) {
          setInviteInvalid(true);
          return;
        }
      }
      setSubmitError(t('error.generic'));
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    const errors = validateClientSide(values, t);
    if (Object.keys(errors).length > 0) {
      setFieldErrors(errors);
      return;
    }
    setFieldErrors({});

    const payload: RegisterRequestBody = {
      name: values.name.trim(),
      surname: values.surname.trim(),
      email: values.email.trim(),
      password: values.password,
      confirmPassword: values.confirmPassword,
      ...(adminInviteToken ? { adminInviteToken } : {}),
    };
    void submitRegistration(payload);
  }

  function handleIdentityChoice(choice: IdentityChoiceValue): void {
    if (!lastPayload) {
      return;
    }
    setConflict(null);
    void submitRegistration({ ...lastPayload, identityChoice: choice });
  }

  const loginHref = next ? `/login?next=${encodeURIComponent(next)}` : '/login';
  const submitting = registerMutation.isPending;

  return (
    <>
      <AuthNavbar />

      <div className="container d-flex align-items-center justify-content-center auth-shell">
        <div className="surface-card auth-card auth-card--wide">
          <div className="p-4">
            {inviteInvalid ? (
              <TokenInvalidState
                title={t('invite.invalidTitle')}
                desc={t('invite.invalidDesc')}
                ctaLabel={t('invite.invalidCta')}
                ctaTo="/login"
              />
            ) : (
              <>
                <div className="text-center mb-4">
                  <div className="auth-icon-header">
                    <i className="bi bi-person-circle" aria-hidden="true" />
                  </div>
                  <H2 text={t('title')} className="mb-0" />
                </div>

                {submitError && (
                  <div className="auth-alert auth-alert--danger mb-3" role="alert">
                    <i className="bi bi-exclamation-triangle-fill auth-alert__icon" aria-hidden="true" />
                    <div className="auth-alert__body">
                      <span className="auth-alert__message">{submitError}</span>
                    </div>
                  </div>
                )}

                <form onSubmit={handleSubmit} aria-label={t('title')} noValidate>
                  <div className="publish-grid publish-grid--two mb-1">
                    <TextInput
                      id="reg-name"
                      label={t('name')}
                      value={values.name}
                      onChange={(event) => updateField('name', event.target.value)}
                      error={fieldErrors.name}
                      required
                      maxLength={NAME_MAX_LENGTH}
                      charCount={false}
                      requiredSrLabel={t('requiredSr')}
                    />
                    <TextInput
                      id="reg-surname"
                      label={t('surname')}
                      value={values.surname}
                      onChange={(event) => updateField('surname', event.target.value)}
                      error={fieldErrors.surname}
                      required
                      maxLength={NAME_MAX_LENGTH}
                      charCount={false}
                      requiredSrLabel={t('requiredSr')}
                    />
                  </div>

                  <div className="mb-1">
                    <TextInput
                      id="reg-email"
                      label={t('email')}
                      type="email"
                      autoComplete="email"
                      value={values.email}
                      onChange={(event) => updateField('email', event.target.value)}
                      error={fieldErrors.email}
                      required
                      disabled={hasInviteToken}
                      maxLength={EMAIL_MAX_LENGTH}
                      charCount={false}
                      requiredSrLabel={t('requiredSr')}
                    />
                    {hasInviteToken && (
                      <p className="form-text text-muted small mb-0 mt-1">
                        <i className="bi bi-lock-fill" aria-hidden="true" /> {t('emailInviteLocked')}
                      </p>
                    )}
                  </div>

                  <div className="mb-1">
                    <TextInput
                      id="reg-password"
                      label={t('password')}
                      type="password"
                      passwordRules
                      autoComplete="new-password"
                      maxLength={PASSWORD_MAX_LENGTH}
                      value={values.password}
                      onChange={(event) => updateField('password', event.target.value)}
                      error={fieldErrors.password}
                      required
                      requiredSrLabel={t('requiredSr')}
                      passwordShowLabel={t('passwordShow')}
                      passwordHideLabel={t('passwordHide')}
                      ruleMinLabel={t('passwordRuleMin')}
                    />
                  </div>

                  <div className="mb-3">
                    <TextInput
                      id="reg-confirm-password"
                      label={t('confirmPassword')}
                      type="password"
                      matchValue={values.password}
                      autoComplete="new-password"
                      maxLength={PASSWORD_MAX_LENGTH}
                      value={values.confirmPassword}
                      onChange={(event) => updateField('confirmPassword', event.target.value)}
                      error={fieldErrors.confirmPassword}
                      required
                      requiredSrLabel={t('requiredSr')}
                      passwordShowLabel={t('passwordShow')}
                      passwordHideLabel={t('passwordHide')}
                      ruleMatchLabel={t('passwordRuleMatch')}
                    />
                  </div>

                  <Button
                    type="submit"
                    text={
                      submitting ? (
                        <>
                          <span className="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true" />
                          {t('submitting')}
                        </>
                      ) : (
                        t('submit')
                      )
                    }
                    disabled={submitting}
                    className="w-100 mb-3"
                  />
                </form>

                <div className="text-center auth-meta-text">
                  <span className="auth-meta-text__muted">{t('hasAccount')} </span>
                  <Link to={loginHref} className="auth-link-bare">
                    {t('login')}
                  </Link>
                </div>
              </>
            )}
          </div>
        </div>
      </div>

      <IdentityConflictModal
        open={conflict !== null}
        title={t('conflict.title')}
        subtitle={t('conflict.subtitle')}
        existingLabel={t('conflict.existing')}
        newLabel={t('conflict.new')}
        nameLabel={t('conflict.name')}
        surnameLabel={t('conflict.surname')}
        keepLabel={t('conflict.keep')}
        existingName={conflict?.existingName ?? ''}
        existingSurname={conflict?.existingSurname ?? ''}
        newName={conflict?.newName ?? ''}
        newSurname={conflict?.newSurname ?? ''}
        onChoose={handleIdentityChoice}
      />
    </>
  );
}
