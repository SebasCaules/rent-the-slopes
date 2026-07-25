// Button — port §3 (`ola 0`). Adaptado del port (`.design-sync/rts-react/src/components/Button.tsx`)
// con el delta D-b (`_ANEXO-reconciliacion-port.md §2`): agrega la prop `to` para navegación interna
// vía React Router `<Link>`; `href` sigue siendo el destino externo (o legacy) con `<a>` plano.
// `text` no tiene default hardcodeado en el port — el caller pasa `t('...')` (D-a no aplica acá).
import type { MouseEventHandler, ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { cx } from '../lib/cx';

export type ButtonVariant =
  | 'primary'
  | 'secondary'
  | 'outline'
  | 'danger'
  | 'danger-soft'
  | 'success'
  | 'success-soft';

export type ButtonSize = 'sm' | 'md' | 'lg';

const VARIANT_CLASS: Record<ButtonVariant, string> = {
  primary: 'btn-primary-custom',
  secondary: 'btn-secondary-custom',
  outline: 'btn-outline-custom',
  danger: 'btn-danger-custom',
  'danger-soft': 'btn-danger-soft-custom',
  success: 'btn-success-custom',
  'success-soft': 'btn-success-soft-custom',
};

const SIZE_CLASS: Record<ButtonSize, string> = {
  sm: 'btn-sm-custom',
  md: 'btn-md-custom',
  lg: 'btn-lg-custom',
};

export interface ButtonProps {
  id?: string;
  /** Visible label. */
  text: ReactNode;
  /** Visual variant; any unknown value falls back to primary (same as button.tag). */
  variant?: ButtonVariant;
  size?: ButtonSize;
  className?: string;
  disabled?: boolean;
  type?: 'button' | 'submit' | 'reset';
  onClick?: MouseEventHandler<HTMLButtonElement | HTMLAnchorElement>;
  /**
   * Internal app route. When set, renders a React Router `<Link>` styled as a button —
   * use for in-app navigation. Takes precedence over `href` when both are set.
   */
  to?: string;
  /** External (or asset) URL. When set (and `to` is not), renders a plain `<a>` styled as a button (never truly disabled — aria-disabled only). */
  href?: string;
  /** Bootstrap Icon class (e.g. "bi-plus-lg") rendered before the label. */
  iconClass?: string;
}

/**
 * Unified action button of the design system: 7 variants x 3 sizes over `.btn-custom`.
 * Renders a React Router `<Link>` when `to` is given, a plain `<a>` when `href` is given
 * (and `to` is not), or a native `<button>` otherwise.
 */
export function Button({
  id,
  text,
  variant = 'primary',
  size = 'md',
  className,
  disabled,
  type = 'button',
  onClick,
  to,
  href,
  iconClass,
}: ButtonProps) {
  const classes = cx(
    'btn btn-custom',
    VARIANT_CLASS[variant] ?? VARIANT_CLASS.primary,
    SIZE_CLASS[size] ?? SIZE_CLASS.md,
    className,
  );
  const icon = iconClass ? (
    <i className={cx('bi', iconClass, 'btn-custom__icon')} aria-hidden="true" />
  ) : null;

  if (to) {
    return (
      <Link to={to} className={classes} aria-disabled={disabled || undefined} onClick={onClick}>
        {icon}
        {text}
      </Link>
    );
  }

  if (href) {
    return (
      <a href={href} className={classes} aria-disabled={disabled || undefined} onClick={onClick}>
        {icon}
        {text}
      </a>
    );
  }
  return (
    <button id={id} type={type} className={classes} disabled={disabled} onClick={onClick}>
      {icon}
      {text}
    </button>
  );
}
