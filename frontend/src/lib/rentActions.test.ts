import { describe, expect, it } from 'vitest';
import { RENT_STATUSES } from './domain';
import { rentActionPatchBody, rentActionsFor } from './rentActions';
import type { RentActionKind, RentRole } from './rentActions';

/** Expected action set per (role, status) — mirrors the matrix in `rentActions.ts`, 24 pairs. */
const EXPECTED: Record<RentRole, Record<string, RentActionKind[]>> = {
  provider: {
    PENDING: ['accept', 'reject'],
    APPROVED: ['cancel'],
    REJECTED: [],
    CANCELLED: [],
    PAYMENT_PENDING: ['cancelPayment', 'acceptPayment'],
    PAYMENT_ACCEPTED: [],
    PAYMENT_CANCELLED: [],
    EXPIRED: [],
    PAYMENT_ACCEPTANCE_EXPIRED: [],
    RETURN_PENDING: ['confirmReturn'],
    RETURNED: [],
    RETURN_LATE: [],
  },
  renter: {
    PENDING: ['cancel'],
    APPROVED: ['initiatePayment', 'markPaidCash', 'cancel'],
    REJECTED: [],
    CANCELLED: [],
    PAYMENT_PENDING: [],
    PAYMENT_ACCEPTED: ['initiateReturn'],
    PAYMENT_CANCELLED: [],
    EXPIRED: [],
    PAYMENT_ACCEPTANCE_EXPIRED: [],
    RETURN_PENDING: [],
    RETURNED: [],
    RETURN_LATE: [],
  },
};

describe('rentActionsFor', () => {
  (['provider', 'renter'] as const).forEach((role) => {
    RENT_STATUSES.forEach((status) => {
      it(`returns the exact action set for role=${role} status=${status}`, () => {
        const result = rentActionsFor(role, status);

        expect(result).toEqual(EXPECTED[role][status]);
      });
    });
  });

  it('gives a provider PENDING rent both accept and reject', () => {
    const result = rentActionsFor('provider', 'PENDING');

    expect(result).toEqual(['accept', 'reject']);
  });

  it('gives a renter APPROVED rent the initiate-payment action', () => {
    const result = rentActionsFor('renter', 'APPROVED');

    expect(result).toContain('initiatePayment');
  });

  it('gives a provider PAYMENT_PENDING rent the accept-payment action', () => {
    const result = rentActionsFor('provider', 'PAYMENT_PENDING');

    expect(result).toContain('acceptPayment');
  });
});

describe('rentActionPatchBody', () => {
  it('accept -> {status: APPROVED}, never ACCEPTED (RentStatus has no such value)', () => {
    expect(rentActionPatchBody('accept')).toEqual({ status: 'APPROVED' });
  });

  it('reject -> {status: REJECTED}', () => {
    expect(rentActionPatchBody('reject')).toEqual({ status: 'REJECTED' });
  });

  it('cancel -> {status: CANCELLED}', () => {
    expect(rentActionPatchBody('cancel')).toEqual({ status: 'CANCELLED' });
  });

  it('initiatePayment -> {paymentMethod: UPLOAD, paymentImageId, status: PAYMENT_PENDING}', () => {
    expect(rentActionPatchBody('initiatePayment', { paymentImageId: 42 })).toEqual({
      paymentMethod: 'UPLOAD',
      paymentImageId: 42,
      status: 'PAYMENT_PENDING',
    });
  });

  it('markPaidCash -> {paymentMethod: CASH, status: PAYMENT_PENDING}, no paymentImageId', () => {
    expect(rentActionPatchBody('markPaidCash')).toEqual({
      paymentMethod: 'CASH',
      status: 'PAYMENT_PENDING',
    });
  });

  it('acceptPayment -> {status: PAYMENT_ACCEPTED}, never ACTIVE (RentStatus has no such value)', () => {
    expect(rentActionPatchBody('acceptPayment')).toEqual({ status: 'PAYMENT_ACCEPTED' });
  });

  it('cancelPayment -> {status: PAYMENT_CANCELLED}', () => {
    expect(rentActionPatchBody('cancelPayment')).toEqual({ status: 'PAYMENT_CANCELLED' });
  });

  it('initiateReturn -> {status: RETURN_PENDING}', () => {
    expect(rentActionPatchBody('initiateReturn')).toEqual({ status: 'RETURN_PENDING' });
  });

  it('confirmReturn -> {status: RETURNED}', () => {
    expect(rentActionPatchBody('confirmReturn')).toEqual({ status: 'RETURNED' });
  });
});
