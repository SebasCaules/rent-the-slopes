// NotificationDot — port §3 (ola 1, S-F1.0). Adaptado del port
// (`.design-sync/rts-react/src/components/NotificationDot.tsx`) sin cambios:
// es puramente presentacional (CSS puro), no tiene props de texto con default
// en español (ariaLabel ya es requerido, sin default que sacar — D-a no
// aplica) y no tiene props de link (D-b no aplica). El estado "hay pendiente"
// lo calcula siempre el padre (Navbar, dashboards, AdminTabs, etc.).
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
