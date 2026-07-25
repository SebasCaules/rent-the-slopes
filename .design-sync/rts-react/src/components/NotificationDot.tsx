import { cx } from '../lib/cx';

export type NotificationDotVariant = 'inline' | 'tab' | 'corner';

export interface NotificationDotProps {
  /** When falsy, nothing renders at all. */
  show?: boolean;
  /** Accessible description of WHY there is a notification. */
  ariaLabel: string;
  /** "inline" (6px inline dot for menu items), "tab" (admin tabs) or "corner" (default — 8px absolutely positioned dot; parent needs `position: relative`). */
  variant?: NotificationDotVariant;
}

/** Small red notification dot (`.notification-dot`), pure CSS; renders nothing when `show` is falsy. */
export function NotificationDot({ show, ariaLabel, variant = 'corner' }: NotificationDotProps) {
  if (!show) {
    return null;
  }
  const variantClass =
    variant === 'inline'
      ? 'notification-dot--inline'
      : variant === 'tab'
        ? 'notification-dot--tab'
        : 'notification-dot--corner';
  return <span className={cx('notification-dot', variantClass)} role="status" aria-label={ariaLabel} />;
}
