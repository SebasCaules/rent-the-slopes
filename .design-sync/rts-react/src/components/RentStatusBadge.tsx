import { cx } from '../lib/cx';

/** The 12 rent lifecycle states (exact enum names from `RentStatus`). */
export type RentStatus =
  | 'PENDING'
  | 'APPROVED'
  | 'PAYMENT_PENDING'
  | 'PAYMENT_ACCEPTED'
  | 'PAYMENT_CANCELLED'
  | 'PAYMENT_ACCEPTANCE_EXPIRED'
  | 'REJECTED'
  | 'CANCELLED'
  | 'EXPIRED'
  | 'RETURN_PENDING'
  | 'RETURNED'
  | 'RETURN_LATE';

interface BadgeSpec {
  /** Suffix of `.rent-badge--{modifier}`. */
  modifier: string;
  /** Spanish label = i18n `rent.status.badge.*` default-locale value. */
  label: string;
  /** Bootstrap Icon class. */
  icon: string;
}

/**
 * Exhaustive status → badge mapping (the JSP's c:choose had no otherwise branch and
 * silently fell back to "pending"; the typed Record forces all 12 cases instead).
 */
const STATUS_BADGE: Record<RentStatus, BadgeSpec> = {
  PENDING: { modifier: 'pending', label: 'Pendiente', icon: 'bi-hourglass-split' },
  APPROVED: { modifier: 'approved', label: 'Aprobada', icon: 'bi-check-circle' },
  PAYMENT_PENDING: { modifier: 'payment-pending', label: 'Pago pendiente', icon: 'bi-credit-card' },
  PAYMENT_ACCEPTED: { modifier: 'payment-accepted', label: 'Pago confirmado', icon: 'bi-check-circle-fill' },
  PAYMENT_CANCELLED: { modifier: 'payment-cancelled', label: 'Pago cancelado', icon: 'bi-x-circle' },
  PAYMENT_ACCEPTANCE_EXPIRED: { modifier: 'payment-expired', label: 'Sin revisar a tiempo', icon: 'bi-clock-history' },
  REJECTED: { modifier: 'rejected', label: 'Rechazada', icon: 'bi-x-circle-fill' },
  CANCELLED: { modifier: 'cancelled', label: 'Cancelada', icon: 'bi-slash-circle' },
  EXPIRED: { modifier: 'expired', label: 'Caducada', icon: 'bi-clock-history' },
  RETURN_PENDING: { modifier: 'return-pending', label: 'Devolución pendiente', icon: 'bi-box-arrow-in-left' },
  RETURNED: { modifier: 'returned', label: 'Devuelto', icon: 'bi-check2-all' },
  RETURN_LATE: { modifier: 'return-late', label: 'Devolución tardía', icon: 'bi-exclamation-triangle' },
};

export interface RentStatusBadgeProps {
  status: RentStatus;
}

/** Pill badge showing a rent's lifecycle state: per-status color modifier, Bootstrap icon and Spanish label. */
export function RentStatusBadge({ status }: RentStatusBadgeProps) {
  const spec = STATUS_BADGE[status];
  return (
    <div className="rent-status-badge-anchor">
      <span className={cx('badge rent-badge', `rent-badge--${spec.modifier}`)}>
        <i className={cx('bi', spec.icon)} aria-hidden="true" />
        {spec.label}
      </span>
    </div>
  );
}
