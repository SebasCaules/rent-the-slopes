// `/verify-email/sent` — S-F0.4 (`04 V2 §4`).
//
// Landing tras el registro (o tras pedir un reenvío desde el estado inválido
// de `/verify-email`): informa que se mandó un mail de verificación a
// `?email=` y ofrece reenviarlo. El reenvío usa el mecanismo unificado de
// token-request (`00 §7.7`, mismo endpoint que `/account/reactivate` —
// `api/queries/verifyEmail.ts`) — el backend decide qué mail manda según el
// estado real de la cuenta y **siempre** responde `202` sin body: el aviso de
// éxito se muestra igual sin importar si el email existe o ya está
// verificado (anti-enumeración).
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { AuthNavbar } from '../../components/AuthNavbar';
import { H2 } from '../../components/H2';
import { P } from '../../components/P';
import { Button } from '../../components/Button';
import { ToastProvider, useToast } from '../../components/ToastProvider';
import { useDocumentTitle } from '../useDocumentTitle';
import { useRequestVerificationEmail } from '../../api/queries/verifyEmail';

// `/verify-email/sent` is registered OUTSIDE `<Layout />` (App.tsx — auth routes render their
// own `AuthNavbar`, no app chrome), so the app-root `<ToastProvider>` mounted inside `Layout`
// is NOT an ancestor here. `useToast()` throws when rendered outside a `<ToastProvider>`
// (ToastProvider.tsx) — mount a local instance so the resend-success toast (DS-15) doesn't
// crash this route. Keep the outer export toast-free and free of the mutation so the local
// provider only wraps what actually needs it.
export function VerifyEmailSentPage() {
  return (
    <ToastProvider>
      <VerifyEmailSentPageContent />
    </ToastProvider>
  );
}

function VerifyEmailSentPageContent() {
  useDocumentTitle('verifyEmailSent.title');

  const { t } = useTranslation('verifyEmail');
  const { show: showToast } = useToast();
  const [searchParams] = useSearchParams();
  const email = searchParams.get('email') ?? '';

  const { mutate, isPending } = useRequestVerificationEmail();

  function handleResend(): void {
    mutate(email, {
      onSuccess: () => {
        showToast(t('sent.resendSent'), 'success');
      },
    });
  }

  return (
    <>
      <AuthNavbar />
      <div className="container d-flex align-items-center justify-content-center auth-shell">
        <div className="surface-card auth-card">
          <div className="p-4">
            <div className="text-center mb-4">
              <div className="auth-icon-header">
                <i className="bi bi-envelope-check" aria-hidden="true" />
              </div>
              <H2 text={t('sent.title')} className="mb-2" />
              <P text={t('sent.desc', { email })} className="auth-info-text" />
            </div>

            <Button
              text={isPending ? t('sent.resending') : t('sent.resend')}
              variant="secondary"
              className="w-100"
              onClick={handleResend}
              disabled={isPending}
            />
          </div>
        </div>
      </div>
    </>
  );
}
