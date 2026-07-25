// RentStatusBadge — S-F1.4 (`04 V1 §4`, `05 §S-F1.4`). 1:1 port of
// `WEB-INF/tags/rent-status-badge.tag`: an exhaustive, TYPED mapping of the 12
// `RentStatus` values to `{modifier, iconClass}` (`Record<RentStatus, ...>` —
// the compiler rejects a missing case). The JSP tag seeds a "pending" default
// before its `c:choose` and silently keeps it for any unmatched status; this
// port has no such silent fallback by construction.
//
// Same convention as `ProductBadge`/`StatusBadgeMenu`: the visible label
// arrives already resolved from the caller (i18n stays out of shared
// components) — only the visual variant (class + icon) is derived from
// `status` here.
import { cx } from '../lib/cx';
import type { RentStatus } from '../lib/domain';

interface RentStatusVisual {
  modifier: string;
  iconClass: string;
}

const RENT_STATUS_VISUALS: Record<RentStatus, RentStatusVisual> = {
  PENDING: { modifier: 'pending', iconClass: 'bi-hourglass-split' },
  APPROVED: { modifier: 'approved', iconClass: 'bi-check-circle' },
  PAYMENT_PENDING: { modifier: 'payment-pending', iconClass: 'bi-credit-card' },
  PAYMENT_ACCEPTED: { modifier: 'payment-accepted', iconClass: 'bi-check-circle-fill' },
  PAYMENT_CANCELLED: { modifier: 'payment-cancelled', iconClass: 'bi-x-circle' },
  PAYMENT_ACCEPTANCE_EXPIRED: { modifier: 'payment-expired', iconClass: 'bi-clock-history' },
  REJECTED: { modifier: 'rejected', iconClass: 'bi-x-circle-fill' },
  CANCELLED: { modifier: 'cancelled', iconClass: 'bi-slash-circle' },
  EXPIRED: { modifier: 'expired', iconClass: 'bi-clock-history' },
  RETURN_PENDING: { modifier: 'return-pending', iconClass: 'bi-box-arrow-in-left' },
  RETURNED: { modifier: 'returned', iconClass: 'bi-check2-all' },
  RETURN_LATE: { modifier: 'return-late', iconClass: 'bi-exclamation-triangle' },
};

export interface RentStatusBadgeProps {
  status: RentStatus;
  /** Visible badge text (resolved by the caller, e.g. `t(\`rentStatus.${RENT_STATUS_SLUG[status]}\`)`). */
  text: string;
  className?: string;
}

/** Rent status pill (`.badge.rent-badge--<modifier>`) with a leading Bootstrap Icon. */
export function RentStatusBadge({ status, text, className }: RentStatusBadgeProps) {
  const visual = RENT_STATUS_VISUALS[status];
  return (
    <span className={cx('badge rent-badge', `rent-badge--${visual.modifier}`, className)}>
      <i className={cx('bi', visual.iconClass)} aria-hidden="true" />
      {text}
    </span>
  );
}
