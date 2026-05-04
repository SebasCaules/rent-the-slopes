package ar.edu.itba.paw.models.enums;

/**
 * Classification of a rent for the renter/provider dashboard sidebar.
 * Date-aware: PAYMENT_ACCEPTED rents split between {@link #ACTIVE} (block_to >= today)
 * and {@link #FINISHED} (block_to < today).
 */
public enum RentDashboardCategory {
    /** PENDING + APPROVED + PAYMENT_PENDING + PAYMENT_ACCEPTED with block_to >= today. */
    ACTIVE,
    /** PAYMENT_ACCEPTED with block_to < today. */
    FINISHED,
    /** EXPIRED + PAYMENT_EXPIRED + PAYMENT_ACCEPTANCE_EXPIRED. */
    EXPIRED,
    /** REJECTED + CANCELLED + PAYMENT_CANCELLED. */
    REJECTED
}
