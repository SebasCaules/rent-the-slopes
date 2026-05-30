package ar.edu.itba.paw.models.enums;

/**
 * The two sub-rows inside the "Finalizadas" dashboard tab.
 * CONFIRMED: PAYMENT_ACCEPTED rents whose block_to >= today (upcoming or in progress).
 * COMPLETED: PAYMENT_ACCEPTED rents whose block_to < today (rental period over).
 */
public enum FinishedDashboardRow implements HasSlug, HasMessageCode {
    CONFIRMED("confirmed"),
    COMPLETED("completed");

    private final String slug;

    FinishedDashboardRow(final String slug) {
        this.slug = slug;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    @Override
    public String getMessageCode() {
        return "enum.finished-dashboard-row." + slug;
    }
}
