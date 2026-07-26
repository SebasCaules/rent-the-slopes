// AuthAlert — NUEVO, no está en el port (`04 V2 §1`, paso S-F0.1). Reemplaza los 4
// bloques `<div class="auth-alert auth-alert--...">` que `webapp/.../auth/login.jsp`
// repetía inline (uno por `${param.error}`: unverified/deactivated/banned/genérico) —
// acá se resuelve renderizando este componente con las props del caso clasificado por
// `LoginPage` a partir del `errorCode` del 401. Clases `.auth-alert*` ya están en el
// bundle CSS (`styles/rts/inline-replacements.css`) — mismo nombre, cero estilos nuevos.
// Texto por props (D-a): el caller pasa `t('...')`, este componente no llama
// `useTranslation`. El CTA es siempre una ruta interna de la app (D-b) — solo
// `unverified`/`deactivated` lo usan, `banned` y el genérico nunca.
import { Link } from 'react-router-dom';
import { cx } from '../lib/cx';

export type AuthAlertVariant = 'warning' | 'info' | 'danger';

export interface AuthAlertProps {
  variant: AuthAlertVariant;
  /** Bootstrap Icon glyph class, e.g. "bi-envelope-exclamation" (the "bi" base class is added automatically). */
  iconClass: string;
  title?: string;
  message: string;
  /** Internal app route for the optional CTA link. */
  ctaTo?: string;
  ctaLabel?: string;
  className?: string;
}

/** Inline auth alert (`.auth-alert`): tinted icon + title + message, with an optional CTA link. */
export function AuthAlert({ variant, iconClass, title, message, ctaTo, ctaLabel, className }: AuthAlertProps) {
  return (
    <div className={cx('auth-alert', `auth-alert--${variant}`, className)} role="alert">
      <i className={cx('bi', iconClass, 'auth-alert__icon')} aria-hidden="true" />
      <div className="auth-alert__body">
        {title && <span className="auth-alert__title">{title}</span>}
        <span className="auth-alert__message">{message}</span>
        {ctaTo && ctaLabel && (
          <Link to={ctaTo} className="auth-alert__cta">
            {ctaLabel}
            <i className="bi bi-arrow-right auth-alert__cta-icon" aria-hidden="true" />
          </Link>
        )}
      </div>
    </div>
  );
}
