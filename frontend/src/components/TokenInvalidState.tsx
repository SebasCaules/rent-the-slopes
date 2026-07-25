// TokenInvalidState — NUEVO, no está en el port (`_ANEXO-reconciliacion-port.md §4`, paso S-F0.0).
// Patrón icono + H2 + P + Button de `webapp/.../views/auth/reset-password-invalid.jsp` — compartido por
// las pantallas de token inválido/expirado (reset-password, verify-email, admin-invite). Texto por
// props (D-a): las pantallas pasan `t('...')`, este componente no llama `useTranslation`. El CTA navega
// vía `<Link>` (Button.to) por default a `/login` — es siempre una ruta interna de la app (D-b).
import { cx } from '../lib/cx';
import { Button } from './Button';
import { H2 } from './H2';
import { P } from './P';

export interface TokenInvalidStateProps {
  /** Resolved heading text (e.g. "Enlace inválido"). */
  title: string;
  /** Resolved body text explaining why the token is invalid/expired. */
  desc: string;
  /** CTA button label (resolved text). */
  ctaLabel: string;
  /** Internal app route for the CTA; defaults to "/login". */
  ctaTo?: string;
  className?: string;
}

/** Icon + H2 + P + Button block shown when a token-based deep link (reset password, verify email, admin invite) is invalid or expired. */
export function TokenInvalidState({ title, desc, ctaLabel, ctaTo = '/login', className }: TokenInvalidStateProps) {
  return (
    <div className={cx('p-4 text-center', className)}>
      <div className="auth-icon-header auth-icon-header--lg">
        <i className="bi bi-exclamation-circle" aria-hidden="true" />
      </div>
      <H2 text={title} className="mb-3" />
      <P text={desc} className="auth-info-text--inline" />
      <Button text={ctaLabel} to={ctaTo} className="w-100 mt-3" />
    </div>
  );
}
