// rentActions — S-F2.3 (`04 V4 §3`, `05 §S-F2.3`). SSOT for the `/rents/:rentId` action panel:
// which buttons a viewer sees for a given (role, RentStatus) pair, and the exact `PATCH
// /rents/{id}` body each action sends. `RENT_ACTIONS_BY_ROLE_AND_STATUS` is a
// `Record<RentRole, Record<RentStatus, RentActionKind[]>>` — TypeScript forces every one of the
// 24 (role x status) cells to be listed explicitly. This is the fix for the silent
// "otherwise" fallback in the legacy `rent-action-panel.tag` (`03 §4.9`): a status this map
// doesn't cover is a compile error here, not a runtime cell that quietly renders nothing (or
// the wrong thing, per A-01).
//
// G-06 (closed 2026-07-25): the "accept" transition body is `{status: "APPROVED"}` — the
// `RentStatus` enum has no `ACCEPTED` value (see `lib/domain.ts`); `04 V4 §3`'s table uses
// "ACCEPTED" as loose prose, not the literal enum name. Likewise "accept payment" is
// `{status: "PAYMENT_ACCEPTED"}`, never `"ACTIVE"` (`RentStatus` has no such value either).
import { RentStatus } from './domain';
import type { RentStatus as RentStatusValue } from './domain';

export type RentRole = 'provider' | 'renter';

export type RentActionKind =
  | 'accept'
  | 'reject'
  | 'cancel'
  | 'initiatePayment'
  | 'markPaidCash'
  | 'cancelPayment'
  | 'acceptPayment'
  | 'initiateReturn'
  | 'confirmReturn';

/**
 * Matriz completa (role x RentStatus) -> acciones disponibles en el panel. Cubre los 24 pares;
 * un status sin acciones (terminal/error/en revisión del otro rol) mapea a `[]`, nunca se omite.
 */
export const RENT_ACTIONS_BY_ROLE_AND_STATUS: Record<RentRole, Record<RentStatusValue, RentActionKind[]>> = {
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
    // initiatePayment (transfer, needs a proof upload) and markPaidCash (no upload) are two
    // distinct buttons; which one(s) render also depends on the rent's paymentPreference
    // snapshot (BOTH/CASH/BANK_TRANSFER) — that filtering happens in <RentActionPanel>, this
    // map only says both actions are *reachable* from APPROVED for the renter.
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

/** Actions reachable for `(role, status)` — the same 24-pair map above, as a function. */
export function rentActionsFor(role: RentRole, status: RentStatusValue): RentActionKind[] {
  return RENT_ACTIONS_BY_ROLE_AND_STATUS[role][status];
}

export interface RentActionPatchContext {
  /** Required only for `initiatePayment` (the id returned by the prior `POST /images`). */
  paymentImageId?: number;
}

/**
 * `PATCH /rents/{id}` body for a given action (`04 V4 §3` transition table). Exhaustive switch:
 * a new `RentActionKind` without a case here is a compile error, not a silently-missing branch.
 */
export function rentActionPatchBody(
  action: RentActionKind,
  ctx: RentActionPatchContext = {},
): Record<string, unknown> {
  switch (action) {
    case 'accept':
      return { status: RentStatus.APPROVED };
    case 'reject':
      return { status: RentStatus.REJECTED };
    case 'cancel':
      return { status: RentStatus.CANCELLED };
    case 'initiatePayment':
      return {
        paymentMethod: 'UPLOAD',
        paymentImageId: ctx.paymentImageId,
        status: RentStatus.PAYMENT_PENDING,
      };
    case 'markPaidCash':
      return { paymentMethod: 'CASH', status: RentStatus.PAYMENT_PENDING };
    case 'acceptPayment':
      return { status: RentStatus.PAYMENT_ACCEPTED };
    case 'cancelPayment':
      return { status: RentStatus.PAYMENT_CANCELLED };
    case 'initiateReturn':
      return { status: RentStatus.RETURN_PENDING };
    case 'confirmReturn':
      return { status: RentStatus.RETURNED };
    default: {
      const exhaustive: never = action;
      throw new Error(`Unhandled rent action: ${String(exhaustive)}`);
    }
  }
}
