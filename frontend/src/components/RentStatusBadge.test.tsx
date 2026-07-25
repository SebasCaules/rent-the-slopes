import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { RentStatusBadge } from './RentStatusBadge';
import { RENT_STATUSES } from '../lib/domain';
import type { RentStatus } from '../lib/domain';

afterEach(() => {
  cleanup();
});

// Exhaustive expectation table — mirrors `WEB-INF/tags/rent-status-badge.tag`'s
// `c:choose` 1:1. `Record<RentStatus, ...>` means this file (like the component
// itself) fails to compile if a 13th status is ever added without an entry here.
const EXPECTED: Record<RentStatus, { modifier: string; iconClass: string }> = {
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

describe('RentStatusBadge', () => {
  it('covers all 12 RentStatus values', () => {
    expect(RENT_STATUSES).toHaveLength(12);
    expect(Object.keys(EXPECTED)).toHaveLength(12);
  });

  it.each(RENT_STATUSES)('renders the exact modifier class + icon for %s', (status) => {
    const { modifier, iconClass } = EXPECTED[status];
    const { container } = render(<RentStatusBadge status={status} text={`Label ${status}`} />);

    const badge = container.querySelector('.rent-badge');
    expect(badge).not.toBeNull();
    expect(badge).toHaveClass(`rent-badge--${modifier}`);
    expect(container.querySelector(`.bi.${iconClass}`)).not.toBeNull();
    expect(screen.getByText(`Label ${status}`)).toBeInTheDocument();
  });

  it('renders no other modifier class than the expected one (no silent fallback)', () => {
    const { container } = render(<RentStatusBadge status="RETURN_LATE" text="x" />);
    const badge = container.querySelector('.rent-badge') as HTMLElement;
    const modifierClasses = Array.from(badge.classList).filter((c) => c.startsWith('rent-badge--'));
    expect(modifierClasses).toEqual(['rent-badge--return-late']);
  });

  it('merges an extra className without dropping the base classes', () => {
    const { container } = render(<RentStatusBadge status="PENDING" text="x" className="ms-2" />);
    const badge = container.querySelector('.rent-badge');
    expect(badge).toHaveClass('badge', 'rent-badge', 'rent-badge--pending', 'ms-2');
  });
});
