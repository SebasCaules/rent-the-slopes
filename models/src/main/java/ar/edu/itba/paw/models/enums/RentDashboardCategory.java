package ar.edu.itba.paw.models.enums;

/**
 * Classification of a rent for the renter/provider dashboard sidebar.
 * The {@link #FINISHED} bucket holds every PAYMENT_ACCEPTED rent (paid and confirmed); the
 * dashboard view further splits it into two rows ("confirmed-upcoming" vs "completed") using
 * the rent's block_to date.
 */
public enum RentDashboardCategory implements HasMessageCode {
    /** PENDING + APPROVED + PAYMENT_PENDING + RETURN_PENDING. */
    ACTIVE,
    /** PAYMENT_ACCEPTED + RETURNED (the view splits by block_to vs today into 2 rows). */
    FINISHED,
    /** EXPIRED + PAYMENT_ACCEPTANCE_EXPIRED + RETURN_LATE. */
    EXPIRED,
    /** REJECTED + CANCELLED + PAYMENT_CANCELLED. */
    REJECTED;

    @Override
    public String getMessageCode() {
        return "enum.rent-dashboard-category." + name().toLowerCase();
    }
}
