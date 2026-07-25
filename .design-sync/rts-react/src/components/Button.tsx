import type { MouseEventHandler, ReactNode } from 'react';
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
  /** When set, renders an <a> styled as a button (never truly disabled — aria-disabled only). */
  href?: string;
  /** Bootstrap Icon class (e.g. "bi-plus-lg") rendered before the label. */
  iconClass?: string;
}

/** Unified action button of the design system: 7 variants x 3 sizes over `.btn-custom`; renders an <a> when `href` is given. */
export function Button({
  id,
  text,
  variant = 'primary',
  size = 'md',
  className,
  disabled,
  type = 'button',
  onClick,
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
