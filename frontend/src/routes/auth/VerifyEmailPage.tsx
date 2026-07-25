// `/verify-email` — S-F0.4 (`04 V2 §4`).
//
// Deep-link del mail de verificación: redime el token temporal contra
// `POST /auth` con `Authorization: Basic base64(email:token)` al montar
// (mismo mecanismo que reset/reactivate, `00 §7`, vía `redeemTempToken` de
// `auth/tempTokenAuth.ts` — no un hook de `api/queries/`, es infraestructura
// de auth compartida, mismo patrón que `LoginPage` llamando `useAuth().login()`
// directo).
//
// Éxito → cuenta verificada + tokens ya persistidos (sessionStorage, S-D.5) +
// login automático: redirige a `/` sin interacción (`04 §4` pantalla 4,
// "login automático → redirect a `/`"). Se mantiene el spinner de "Verificando"
// hasta que el `navigate()` se dispara, así nunca hay un flash de pantalla
// intermedia.
//
// `410 Gone` (token consumido/expirado) → `TokenInvalidState` compartido, con
// el mismo CTA "Volver al inicio de sesión" que `reset-password-invalid.jsp` /
// `verify-email-invalid.jsp` (clave backend `auth.reset.backToLogin`, siempre
// a `/login` — el `ctaTo` default del componente). Un link malformado (falta
// `token` o `email`) recibe el mismo tratamiento sin pegarle a la red.
import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { AuthNavbar } from '../../components/AuthNavbar';
import { H2 } from '../../components/H2';
import { P } from '../../components/P';
import { TokenInvalidState } from '../../components/TokenInvalidState';
import { useDocumentTitle } from '../useDocumentTitle';
import { redeemTempToken } from '../../auth/tempTokenAuth';

type VerifyStatus = 'verifying' | 'invalid';

export function VerifyEmailPage() {
  useDocumentTitle('verifyEmail.title');

  const { t } = useTranslation('verifyEmail');
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const token = searchParams.get('token') ?? '';
  const email = searchParams.get('email') ?? '';

  const [status, setStatus] = useState<VerifyStatus>(token && email ? 'verifying' : 'invalid');

  useEffect(() => {
    if (!token || !email) {
      return;
    }
    let cancelled = false;

    redeemTempToken(email, token)
      .then(() => {
        if (!cancelled) {
          // Tokens ya persistidos por `redeemTempToken` — login automático,
          // redirect inmediato sin pantalla de confirmación intermedia.
          navigate('/', { replace: true });
        }
      })
      .catch(() => {
        // Cualquier falla (410 esperado, o algo inesperado) termina en el
        // mismo estado "inválido" — nunca deja el spinner colgado.
        if (!cancelled) {
          setStatus('invalid');
        }
      });

    return () => {
      cancelled = true;
    };
  }, [token, email, navigate]);

  return (
    <>
      <AuthNavbar />
      <div className="container d-flex align-items-center justify-content-center auth-shell">
        <div className="surface-card auth-card">
          {status === 'verifying' && (
            <div className="p-4 text-center" role="status" aria-live="polite">
              <div className="auth-icon-header auth-icon-header--lg">
                <span className="spinner-border" aria-hidden="true" />
              </div>
              <H2 text={t('verifying.title')} className="mb-2" />
              <P text={t('verifying.desc')} className="auth-info-text--inline" />
            </div>
          )}

          {status === 'invalid' && (
            <TokenInvalidState title={t('invalid.title')} desc={t('invalid.desc')} ctaLabel={t('invalid.cta')} />
          )}
        </div>
      </div>
    </>
  );
}
