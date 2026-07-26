// `/account/reactivate` — S-F0.5 (`04 V2 §5` reconciliado con `04 §2 D-05`/
// `D-11`, `05 §S-F0.5`).
//
// Pantalla pública que SOLO dispara el mecanismo de token-temporal unificado
// (`00 §7.7`): `POST /users` con el MIME `token-request` + `{email}`. El
// backend siempre responde `202` sin body, exista o no el email — anti-
// enumeración — así que tras un submit exitoso se muestra el mismo aviso
// neutro sin importar el estado real de la cuenta. NO existe reactivación
// por password directa en el contrato: la redención del token (la que
// re-habilita la cuenta) la hace la pantalla `/verify-email` vía
// `POST /auth` con `Authorization: Basic base64(email:token)`.
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { AuthAlert } from '../../components/AuthAlert';
import { AuthNavbar } from '../../components/AuthNavbar';
import { H2 } from '../../components/H2';
import { P } from '../../components/P';
import { TextInput } from '../../components/TextInput';
import { Button } from '../../components/Button';
import { useDocumentTitle } from '../useDocumentTitle';
import { useRequestAccountReactivation } from '../../api/queries/reactivate';

export function ReactivateAccountPage() {
  useDocumentTitle('reactivate.title');

  const { t } = useTranslation('reactivate');
  const [searchParams] = useSearchParams();

  const [email, setEmail] = useState(searchParams.get('email') ?? '');
  const { mutate, isPending, isSuccess, isError } = useRequestAccountReactivation();

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    mutate(email);
  }

  return (
    <>
      <AuthNavbar />
      <div className="container d-flex align-items-center justify-content-center auth-shell">
        <div className="surface-card auth-card">
          <div className="p-4">
            {isSuccess ? (
              <div className="text-center">
                <div className="auth-icon-header">
                  <i className="bi bi-envelope-check" aria-hidden="true" />
                </div>
                <H2 text={t('sent.title')} className="mb-0" />
                <P text={t('sent.desc', { email })} className="text-muted mt-2 mb-4" />
                <Link to="/login" className="auth-link-bare auth-link-bare--sm">
                  <i className="bi bi-arrow-left me-1" aria-hidden="true" />
                  {t('backToLogin')}
                </Link>
              </div>
            ) : (
              <>
                <div className="text-center mb-4">
                  <div className="auth-icon-header">
                    <i className="bi bi-arrow-counterclockwise" aria-hidden="true" />
                  </div>
                  <H2 text={t('title')} className="mb-0" />
                  <P text={t('help')} className="text-muted mt-2 mb-0" />
                </div>

                <form onSubmit={handleSubmit} aria-label={t('title')}>
                  <div className="mb-3">
                    <TextInput
                      id="reactivate-email"
                      label={t('email')}
                      type="email"
                      autoComplete="email"
                      required
                      requiredSrLabel={t('form.requiredSr')}
                      maxLength={254}
                      value={email}
                      onChange={(event) => setEmail(event.target.value)}
                    />
                  </div>

                  {isError && (
                    <AuthAlert
                      variant="danger"
                      iconClass="bi-exclamation-triangle-fill"
                      message={t('error')}
                      className="mb-3"
                    />
                  )}

                  <Button
                    type="submit"
                    text={isPending ? t('submitting') : t('submit')}
                    disabled={isPending}
                    className="w-100"
                  />
                </form>

                <div className="text-center mt-3">
                  <Link to="/login" className="auth-link-bare auth-link-bare--sm">
                    <i className="bi bi-arrow-left me-1" aria-hidden="true" />
                    {t('backToLogin')}
                  </Link>
                </div>
              </>
            )}
          </div>
        </div>
      </div>
    </>
  );
}
