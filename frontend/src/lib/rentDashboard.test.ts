import { describe, expect, it } from 'vitest';
import { groupActiveRents, groupFinishedRents } from './rentDashboard';
import { RENT_STATUSES, RentStatus } from './domain';
import type { DashboardRent } from './rentDashboard';

function rent(rentStatus: RentStatus, finished = false, id = 0): DashboardRent & { id: number } {
  return { id, rentStatus, finished };
}

describe('groupActiveRents', () => {
  it('covers all 12 RentStatus values distributed across the 4 ACTIVE rows + non-ACTIVE noise', () => {
    // 1. Arrange — one rent per RentStatus (12 total): 4 land in ACTIVE rows, 8 are ignored noise
    // (REJECTED/CANCELLED/PAYMENT_ACCEPTED/PAYMENT_CANCELLED/EXPIRED/PAYMENT_ACCEPTANCE_EXPIRED/RETURNED/RETURN_LATE).
    expect(RENT_STATUSES).toHaveLength(12);
    const rents = RENT_STATUSES.map((status, index) => rent(status, false, index));

    // 2. Exercise
    const rows = groupActiveRents(rents);

    // 3. Assert — exact row order (mirrors RentServiceImpl.ACTIVE_ROW_ORDER) + exact bucketing
    expect(rows.map((r) => r.slug)).toEqual([
      'pending',
      'approved',
      'payment-pending',
      'return-pending',
    ]);
    expect(rows.find((r) => r.slug === 'pending')!.items).toEqual([rent(RentStatus.PENDING, false, 0)]);
    expect(rows.find((r) => r.slug === 'approved')!.items).toEqual([rent(RentStatus.APPROVED, false, 1)]);
    expect(rows.find((r) => r.slug === 'payment-pending')!.items).toEqual([
      rent(RentStatus.PAYMENT_PENDING, false, 4),
    ]);
    expect(rows.find((r) => r.slug === 'return-pending')!.items).toEqual([
      rent(RentStatus.RETURN_PENDING, false, 9),
    ]);
  });

  it('keeps a row present with empty items when no rent matches it, instead of omitting the row', () => {
    // 1. Arrange
    const rents = [rent(RentStatus.PENDING, false, 0)];

    // 2. Exercise
    const rows = groupActiveRents(rents);

    // 3. Assert
    expect(rows).toHaveLength(4);
    expect(rows.find((r) => r.slug === 'approved')!.items).toEqual([]);
    expect(rows.find((r) => r.slug === 'payment-pending')!.items).toEqual([]);
    expect(rows.find((r) => r.slug === 'return-pending')!.items).toEqual([]);
  });

  it('buckets multiple rents sharing the same status into the same row, preserving input order', () => {
    // 1. Arrange
    const a = rent(RentStatus.PENDING, false, 1);
    const b = rent(RentStatus.PENDING, false, 2);

    // 2. Exercise
    const rows = groupActiveRents([a, b]);

    // 3. Assert
    expect(rows.find((r) => r.slug === 'pending')!.items).toEqual([a, b]);
  });
});

describe('groupFinishedRents', () => {
  it('splits PAYMENT_ACCEPTED rents into confirmed (finished=false) / completed (finished=true), confirmed first', () => {
    // 1. Arrange
    const confirmed = rent(RentStatus.PAYMENT_ACCEPTED, false, 1);
    const completed = rent(RentStatus.PAYMENT_ACCEPTED, true, 2);

    // 2. Exercise
    const rows = groupFinishedRents([confirmed, completed]);

    // 3. Assert
    expect(rows.map((r) => r.slug)).toEqual(['confirmed', 'completed']);
    expect(rows[0].items).toEqual([confirmed]);
    expect(rows[1].items).toEqual([completed]);
  });

  it('returns both rows present but empty when there are no finished-tab rents', () => {
    // 1. Arrange
    // (no inserts — empty input)

    // 2. Exercise
    const rows = groupFinishedRents([]);

    // 3. Assert
    expect(rows).toEqual([
      { slug: 'confirmed', items: [] },
      { slug: 'completed', items: [] },
    ]);
  });
});
