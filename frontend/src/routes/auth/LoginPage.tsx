// `/login` — S-F0.1 (`04 V2 §1`, `05 §S-F0.1`). Final design/markup for the login
// screen; the stub at `routes/LoginPage.tsx` (S-D.4, mecánica de auth mínima) stays
// untouched — the orchestrator re-wires `App.tsx`'s route to this file, not this piece.
//
// Auth mechanics are already solved (S-D.1/D.3): `useAuth().login()` calls
// `authApi.postAuthBasic` with `Authorization: Basic base64(email:password)` — never
// plaintext (`00 §6 R24`) — and persists the rotated tokens. This piece adds the final
// markup + the `errorCode` -> `AuthAlert` mapping for the 401 cases + the
// "forgot password" modal (`POST /users` with the token-request MIME, `00 §7.7`).
import { useState } from 'react';
import type { ChangeEvent, FormEvent } from 'react';
import { Link, Navigate, useLocation, useNavigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../auth/AuthContext';
import { useDocumentTitle } from '../useDocumentTitle';
import { useTokenRequestMutation } from '../../api/queries/auth';
import { isHttpStatus, extractErrorCode, extractFieldError } from '../../api/errors';
import { AuthNavbar } from '../../components/AuthNavbar';
import { H2 } from '../../components/H2';
import { TextInput } from '../../components/TextInput';
import { Button } from '../../components/Button';
import { AuthAlert } from '../../components/AuthAlert';
import type { AuthAlertVariant } from '../../components/AuthAlert';
import { ForgotPasswordModal } from '../../components/ForgotPasswordModal';
import { FeedbackModal } from '../../components/FeedbackModal';

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** Shape of the `location.state` this screen can be navigated to with. */
interface LoginLocationState {
  /** Set by `ResetPasswordPage` after a successful `PATCH /users/{id}` password change. */
  resetSuccess?: boolean;
  /** Set by a logout/register flow that lands the user back here — rendered as an inline flash, not a modal. */
  flash?: 'loggedOut' | 'registered';
}

interface LoginErrorInfo {
  variant: AuthAlertVariant;
  iconClass: string;
  title: string;
  message: string;
  ctaTo?: string;
  ctaLabel?: string;
}

interface FieldErrors {
  email?: string;
  password?: string;
}

export function LoginPage() {
  const { t: tc } = useTranslation('common');
  useDocumentTitle('login.title');
  const { t } = useTranslation('login');

  const { login, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const locationState = (location.state ?? null) as LoginLocationState | null;
  const [searchParams] = useSearchParams();
  const nextParam = searchParams.get('next');
  const next = nextParam ?? '/';
  const registerTo = nextParam ? `/register?next=${encodeURIComponent(nextParam)}` : '/register';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [authError, setAuthError] = useState<LoginErrorInfo | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const [forgotOpen, setForgotOpen] = useState(false);
  const [forgotSentOpen, setForgotSentOpen] = useState(false);
  const [forgotFieldError, setForgotFieldError] = useState<string | undefined>(undefined);
  const tokenRequest = useTokenRequestMutation();

  // Consumed once from the initial `location.state` — read via lazy `useState`
  // initializer so a later in-place `navigate()` (e.g. the redirect-on-guard
  // below) doesn't re-trigger it.
  const [resetSuccessOpen, setResetSuccessOpen] = useState<boolean>(() => Boolean(locationState?.resetSuccess));
  const flash = locationState?.flash;
  const flashTitle = flash === 'loggedOut' ? t('loggedOut') : flash === 'registered' ? t('registered') : null;

  function resolveLoginError(error: unknown): LoginErrorInfo {
    if (isHttpStatus(error, 401)) {
      const code = extractErrorCode(error);
      const trimmedEmail = encodeURIComponent(email.trim());

      if (code === 'UNVERIFIED') {
        return {
          variant: 'warning',
          iconClass: 'bi-envelope-exclamation',
          title: t('error.unverified.heading'),
          message: t('error.unverified.message'),
          ctaTo: `/verify-email/sent?email=${trimmedEmail}`,
          ctaLabel: t('error.unverified.cta'),
        };
      }
      if (code === 'DEACTIVATED') {
        return {
          variant: 'info',
          iconClass: 'bi-info-circle',
          title: t('error.deactivated.heading'),
          message: t('error.deactivated.message'),
          ctaTo: `/account/reactivate?email=${trimmedEmail}`,
          ctaLabel: t('error.deactivated.cta'),
        };
      }
      if (code === 'BANNED') {
        return {
          variant: 'danger',
          iconClass: 'bi-slash-circle',
          title: t('error.banned.heading'),
          message: t('error.banned.message'),
        };
      }
    }

    // Any other errorCode (or its absence — wrong credentials, network error,
    // 5xx) falls into the generic bucket. Not a 5th case.
    return {
      variant: 'danger',
      iconClass: 'bi-exclamation-circle',
      title: t('error.heading'),
      message: t('error.message'),
    };
  }

  function validate(): FieldErrors {
    const errors: FieldErrors = {};
    const trimmedEmail = email.trim();
    if (!trimmedEmail) {
      errors.email = t('validation.required');
    } else if (!EMAIL_PATTERN.test(trimmedEmail)) {
      errors.email = t('validation.emailInvalid');
    }
    if (!password) {
      errors.password = t('validation.required');
    }
    return errors;
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();

    // Login is Basic auth, not a `@Valid` Jersey resource (04 V2 §1) — 400
    // mapping does not apply here; empty email/password are validated
    // client-side before the Basic header is even built.
    const errors = validate();
    setFieldErrors(errors);
    if (errors.email || errors.password) {
      return;
    }

    setAuthError(null);
    setSubmitting(true);
    try {
      await login(email.trim(), password, rememberMe);
      navigate(next, { replace: true });
    } catch (error) {
      setAuthError(resolveLoginError(error));
    } finally {
      setSubmitting(false);
    }
  }

  function handleEmailChange(event: ChangeEvent<HTMLInputElement>): void {
    setEmail(event.target.value);
    setFieldErrors((prev) => (prev.email ? { ...prev, email: undefined } : prev));
  }

  function handlePasswordChange(event: ChangeEvent<HTMLInputElement>): void {
    setPassword(event.target.value);
    setFieldErrors((prev) => (prev.password ? { ...prev, password: undefined } : prev));
  }

  function handleForgotSubmit(forgotEmail: string): void {
    setForgotFieldError(undefined);
    tokenRequest.mutate(
      { email: forgotEmail },
      {
        onSuccess: () => {
          setForgotOpen(false);
          setForgotSentOpen(true);
        },
        onError: (error) => {
          // Anti-enumeration mails always succeed unless the MIME validator
          // itself rejects the body (400 `ErrorDto{field:"email"}`) — map it
          // onto the modal's input instead of failing silently.
          if (isHttpStatus(error, 400)) {
            setForgotFieldError(extractFieldError(error, 'email'));
          }
        },
      },
    );
  }

  // Guard (04 V2 §1): a valid token already in `tokenStore` means the form
  // never renders — redirect straight to `next` (or `/`), mirroring the
  // server-side `if (loggedUser != null) redirect`. Placed after every hook
  // call above so the hook-call count never differs between renders.
  if (isAuthenticated) {
    return <Navigate to={next} replace />;
  }

  return (
    <>
      <AuthNavbar />

      <div className="container d-flex align-items-center justify-content-center auth-shell">
        <div className="surface-card auth-card">
          <div className="p-4">
            <div className="text-center mb-4">
              <div className="auth-icon-header">
                <i className="bi bi-person-circle" aria-hidden="true" />
              </div>
              <H2 text={tc('login.title')} className="mb-0" />
            </div>

            {authError ? (
              <AuthAlert
                variant={authError.variant}
                iconClass={authError.iconClass}
                title={authError.title}
                message={authError.message}
                ctaTo={authError.ctaTo}
                ctaLabel={authError.ctaLabel}
                className="mb-3"
              />
            ) : (
              flashTitle && (
                <AuthAlert
                  variant="info"
                  iconClass="bi-check-circle"
                  title={flashTitle}
                  message=""
                  className="mb-3"
                />
              )
            )}

            <form onSubmit={handleSubmit} noValidate>
              <div className="mb-3">
                <TextInput
                  id="login-email"
                  label={t('email')}
                  type="email"
                  autoComplete="email"
                  value={email}
                  onChange={handleEmailChange}
                  error={fieldErrors.email}
                  maxLength={255}
                  charCount={false}
                />
              </div>

              <div className="mb-2">
                <TextInput
                  id="login-password"
                  label={t('password')}
                  type="password"
                  autoComplete="current-password"
                  value={password}
                  onChange={handlePasswordChange}
                  error={fieldErrors.password}
                  maxLength={100}
                  passwordShowLabel={t('passwordShow')}
                  passwordHideLabel={t('passwordHide')}
                />
              </div>

              <div className="text-end mb-3">
                <button
                  type="button"
                  className="btn btn-link p-0 text-decoration-none auth-link-bare auth-link-bare--sm"
                  onClick={() => {
                    setForgotFieldError(undefined);
                    setForgotOpen(true);
                  }}
                >
                  {t('forgotPassword')}
                </button>
              </div>

              <div className="form-check mb-4">
                <input
                  type="checkbox"
                  id="login-rememberMe"
                  className="form-check-input"
                  checked={rememberMe}
                  onChange={(event) => setRememberMe(event.target.checked)}
                />
                <label htmlFor="login-rememberMe" className="form-check-label auth-secondary-text">
                  {t('rememberMe')}
                </label>
              </div>

              <Button
                type="submit"
                text={submitting ? t('submitting') : t('submit')}
                className="w-100 mb-3"
                disabled={submitting}
              />
            </form>

            <div className="text-center auth-meta-text">
              <span className="auth-meta-text__muted">{t('noAccount')} </span>
              <Link className="auth-link-bare" to={registerTo}>
                {t('register')}
              </Link>
            </div>
          </div>
        </div>
      </div>

      <ForgotPasswordModal
        open={forgotOpen}
        onClose={() => setForgotOpen(false)}
        onSubmit={handleForgotSubmit}
        onEmailChange={() => setForgotFieldError(undefined)}
        isPending={tokenRequest.isPending}
        error={forgotFieldError}
        title={t('forgot.title')}
        description={t('forgot.description')}
        emailLabel={t('forgot.email')}
        submitLabel={t('forgot.submit')}
        sendingLabel={t('forgot.sending')}
        cancelLabel={t('forgot.cancel')}
        closeLabel={t('forgot.close')}
        requiredLabel={t('validation.required')}
        emailInvalidLabel={t('validation.emailInvalid')}
      />

      <FeedbackModal
        open={forgotSentOpen}
        onClose={() => setForgotSentOpen(false)}
        iconClass="bi bi-envelope-check-fill"
        title={t('forgot.sent.title')}
        body={t('forgot.sent.desc')}
        ctaText={t('forgot.sent.understood')}
      />

      <FeedbackModal
        open={resetSuccessOpen}
        onClose={() => setResetSuccessOpen(false)}
        iconClass="bi bi-check-circle-fill"
        title={t('resetSuccess.title')}
        body={t('resetSuccess.desc')}
        ctaText={t('resetSuccess.cta')}
        staticBackdrop
      />
    </>
  );
}
