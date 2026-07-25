// `/reset-password` — S-F0.3 (`04 V2 §3`).
//
// Dos ramas mutuamente excluyentes según los query params:
//
// - Con `?token=&email=` (deep-link del mail, `00 §7.3`): al montar se redime
//   el token temporal vía `POST /auth` Basic email:token (`redeemTempToken`,
//   igual patrón que `login()`). `200` → habilita el form de password nueva;
//   `410`/cualquier error → `<TokenInvalidState>`. El submit del form nuevo
//   hace `PATCH /users/{id} {password}` (el id sale del `_links.self` del
//   body de la redención, no un claim de JWT — ver `tempTokenAuth.ts`) con el
//   access token temporal como Bearer; no manda `token` en el body porque la
//   identidad ya la prueba ese Bearer. Al confirmar (`200`) navega a `/login`
//   pasando `state: { resetSuccess: true }` — `LoginPage` (`resetSuccessOpen`,
//   `resetSuccess.*` en `login.json`) lee ese flag y muestra la confirmación
//   (mismo contenido que `login.jsp:250-263` / `auth.reset.success.*`); ver el
//   comentario de `LoginLocationState` en `LoginPage.tsx`.
// - Sin token (visita directa a la ruta): form para pedir el mail — mismo
//   mecanismo unificado de `00 §7.7` que el "olvidé mi contraseña" de
//   `/login`, siempre resuelve con el mensaje neutro (anti-enumeración). El
//   email se valida client-side (formato + `@Size(max=255)`, espejo de
//   `ForgotPasswordForm.java`) antes de disparar la mutation.
import { useEffect, useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import axios from 'axios';
import { AuthNavbar } from '../../components/AuthNavbar';
import { H2 } from '../../components/H2';
import { P } from '../../components/P';
import { TextInput } from '../../components/TextInput';
import { Button } from '../../components/Button';
import { TokenInvalidState } from '../../components/TokenInvalidState';
import { redeemTempToken } from '../../auth/tempTokenAuth';
import * as tokenStore from '../../auth/tokenStore';
import { usePatchPassword, useRequestResetEmail } from '../../api/queries/resetPassword';
import { useDocumentTitle } from '../useDocumentTitle';

const PASSWORD_MIN_LENGTH = 8;
const PASSWORD_MAX_LENGTH = 100;
const EMAIL_MAX_LENGTH = 255;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

type RedemptionState = 'redeeming' | 'invalid' | 'ready';

interface PasswordFieldErrors {
  password?: string;
  confirmPassword?: string;
}

/** Mapea un 400 `ErrorDto[]` (`{field, errorMessage}`) a los campos del form de password nueva. */
function mapPasswordFieldErrors(error: unknown): PasswordFieldErrors {
  if (!axios.isAxiosError(error) || error.response?.status !== 400 || !Array.isArray(error.response.data)) {
    return {};
  }
  const errors: PasswordFieldErrors = {};
  for (const item of error.response.data as { field?: string; errorMessage?: string }[]) {
    if (item.field === 'password' && item.errorMessage) {
      errors.password = item.errorMessage;
    }
    if (item.field === 'confirmPassword' && item.errorMessage) {
      errors.confirmPassword = item.errorMessage;
    }
  }
  return errors;
}

export function ResetPasswordPage() {
  useDocumentTitle('resetPassword.title');
  const { t } = useTranslation('resetPassword');
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const email = searchParams.get('email');
  const hasToken = Boolean(token && email);

  // --- Rama sin token: pedir el mail (anti-enumeración) ---
  const requestResetEmail = useRequestResetEmail();
  const [requestEmail, setRequestEmail] = useState('');
  const [requestSent, setRequestSent] = useState(false);
  const [requestEmailError, setRequestEmailError] = useState<string | undefined>(undefined);

  function validateRequestEmail(value: string): string | undefined {
    const trimmed = value.trim();
    if (!trimmed) {
      return t('request.validation.required');
    }
    if (!EMAIL_PATTERN.test(trimmed) || trimmed.length > EMAIL_MAX_LENGTH) {
      return t('request.validation.emailInvalid');
    }
    return undefined;
  }

  function handleRequestEmailChange(event: ChangeEvent<HTMLInputElement>): void {
    setRequestEmail(event.target.value);
    setRequestEmailError((prev) => (prev ? undefined : prev));
  }

  async function handleRequestSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    const error = validateRequestEmail(requestEmail);
    setRequestEmailError(error);
    if (error) {
      return;
    }
    try {
      await requestResetEmail.mutateAsync(requestEmail.trim());
    } catch {
      // anti-enumeración: la UI no distingue éxito de error acá.
    } finally {
      setRequestSent(true);
    }
  }

  // --- Rama con token: redención + form de password nueva ---
  const [redemption, setRedemption] = useState<RedemptionState>('redeeming');
  const [userId, setUserId] = useState<number | null>(null);

  useEffect(() => {
    if (!hasToken || !token || !email) {
      return;
    }
    let cancelled = false;
    redeemTempToken(email, token)
      .then((result) => {
        if (cancelled) {
          return;
        }
        setUserId(result.userId);
        setRedemption('ready');
      })
      .catch(() => {
        if (cancelled) {
          return;
        }
        setRedemption('invalid');
      });
    return () => {
      cancelled = true;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [hasToken, token, email]);

  const patchPassword = usePatchPassword(userId);
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState<PasswordFieldErrors>({});

  const passwordValid = password.length >= PASSWORD_MIN_LENGTH && password.length <= PASSWORD_MAX_LENGTH;
  const confirmValid = confirmPassword.length > 0 && confirmPassword === password;
  const canSubmit = passwordValid && confirmValid && !patchPassword.isPending;

  async function handlePasswordSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (!passwordValid || !confirmValid) {
      return;
    }
    setFieldErrors({});
    try {
      await patchPassword.mutateAsync({ password });
      // Limpia los tokens temporales — el usuario inicia sesión de nuevo, ya
      // con la password nueva, en vez de quedar logueado por la sesión de
      // redención. `resetSuccess: true` hace que `LoginPage` muestre la
      // confirmación (ver comentario de cabecera).
      tokenStore.clear();
      navigate('/login', { replace: true, state: { resetSuccess: true } });
    } catch (error) {
      setFieldErrors(mapPasswordFieldErrors(error));
    }
  }

  return (
    <>
      <AuthNavbar />
      <div className="container d-flex align-items-center justify-content-center auth-shell">
        <div className="surface-card auth-card">
          <div className="p-4">
            {!hasToken ? (
              requestSent ? (
                <div className="text-center">
                  <div className="auth-icon-header">
                    <i className="bi bi-envelope-check" aria-hidden="true" />
                  </div>
                  <H2 text={t('request.sentTitle')} className="mb-3" />
                  <P text={t('request.sentDesc')} className="auth-info-text--inline" />
                  <Button text={t('backToLogin')} to="/login" className="w-100 mt-3" />
                </div>
              ) : (
                <>
                  <div className="text-center mb-4">
                    <div className="auth-icon-header">
                      <i className="bi bi-shield-lock" aria-hidden="true" />
                    </div>
                    <H2 text={t('request.title')} className="mb-0" />
                  </div>
                  <P text={t('request.desc')} className="mb-3" />
                  <form onSubmit={handleRequestSubmit} aria-label={t('request.title')} noValidate>
                    <div className="mb-3">
                      <TextInput
                        id="reset-request-email"
                        label={t('request.email')}
                        type="email"
                        value={requestEmail}
                        onChange={handleRequestEmailChange}
                        error={requestEmailError}
                        autoComplete="email"
                        maxLength={EMAIL_MAX_LENGTH}
                        charCount={false}
                      />
                    </div>
                    <Button
                      type="submit"
                      text={requestResetEmail.isPending ? t('request.sending') : t('request.submit')}
                      className="w-100"
                      disabled={requestResetEmail.isPending}
                    />
                  </form>
                </>
              )
            ) : redemption === 'redeeming' ? (
              <div className="text-center py-4">
                <P text={t('validating')} />
              </div>
            ) : redemption === 'invalid' ? (
              <TokenInvalidState title={t('title')} desc={t('invalidDesc')} ctaLabel={t('backToLogin')} ctaTo="/login" />
            ) : (
              <>
                <div className="text-center mb-4">
                  <div className="auth-icon-header">
                    <i className="bi bi-shield-lock" aria-hidden="true" />
                  </div>
                  <H2 text={t('title')} className="mb-0" />
                </div>
                <form onSubmit={handlePasswordSubmit} aria-label={t('title')}>
                  <div className="mb-3">
                    <TextInput
                      id="reset-new-password"
                      label={t('password')}
                      type="password"
                      value={password}
                      onChange={(event) => setPassword(event.target.value)}
                      error={fieldErrors.password}
                      passwordRules
                      autoComplete="new-password"
                      maxLength={PASSWORD_MAX_LENGTH}
                      passwordShowLabel={t('form.passwordShow')}
                      passwordHideLabel={t('form.passwordHide')}
                      ruleMinLabel={t('form.ruleMin')}
                    />
                  </div>
                  <div className="mb-3">
                    <TextInput
                      id="reset-confirm-password"
                      label={t('confirmPassword')}
                      type="password"
                      value={confirmPassword}
                      onChange={(event) => setConfirmPassword(event.target.value)}
                      error={fieldErrors.confirmPassword}
                      matchValue={password}
                      autoComplete="new-password"
                      maxLength={PASSWORD_MAX_LENGTH}
                      passwordShowLabel={t('form.passwordShow')}
                      passwordHideLabel={t('form.passwordHide')}
                      ruleMatchLabel={t('form.ruleMatch')}
                    />
                  </div>
                  <Button
                    type="submit"
                    text={patchPassword.isPending ? t('submitting') : t('submit')}
                    className="w-100"
                    disabled={!canSubmit}
                  />
                </form>
              </>
            )}
          </div>
        </div>
      </div>
    </>
  );
}
