package ar.edu.itba.paw.services.dto;

/**
 * Pre-computed boolean flags consumed by the navbar to render notification dots.
 *
 * <p>Populated once per request (via {@code NavbarService}) using lightweight EXISTS-style queries
 * (no entity hydration, no full counts). Each flag is {@code false} when the underlying signal is
 * absent or when the user is not logged in. Pure data carrier — the derived accessors only OR the
 * carrier's own fields, they hold no business logic.</p>
 */
public final class NavbarCounters {

    public static final NavbarCounters EMPTY = new NavbarCounters(false, false, false, false, false, false);

    private final boolean renterPending;
    private final boolean providerPending;
    private final boolean listingsPending;
    private final boolean emailUnverified;
    private final boolean adminReportsPending;
    private final boolean adminLocationsPending;

    public NavbarCounters(final boolean renterPending,
                          final boolean providerPending,
                          final boolean listingsPending,
                          final boolean emailUnverified,
                          final boolean adminReportsPending,
                          final boolean adminLocationsPending) {
        this.renterPending = renterPending;
        this.providerPending = providerPending;
        this.listingsPending = listingsPending;
        this.emailUnverified = emailUnverified;
        this.adminReportsPending = adminReportsPending;
        this.adminLocationsPending = adminLocationsPending;
    }

    public boolean isRenterPending() { return renterPending; }
    public boolean isProviderPending() { return providerPending; }

    /**
     * True iff the provider has a pending admin question to answer (a moderation report awaiting
     * the provider's response). Drives the dot on the "My listings" menu item, since that is where
     * the moderation inbox ({@code /my-listings/reports}) lives.
     */
    public boolean isListingsPending() { return listingsPending; }

    public boolean isEmailUnverified() { return emailUnverified; }
    public boolean isAdminReportsPending() { return adminReportsPending; }
    public boolean isAdminLocationsPending() { return adminLocationsPending; }

    /** True iff any user-level signal is pending (excludes admin signals). */
    public boolean isProfilePending() {
        return emailUnverified;
    }

    /** True iff any admin-level signal is pending. */
    public boolean isAdminPending() {
        return adminReportsPending || adminLocationsPending;
    }

    /** True iff at least one dot would be rendered anywhere — drives the avatar-level dot. */
    public boolean isAnyPending() {
        return renterPending || providerPending || listingsPending || emailUnverified
                || adminReportsPending || adminLocationsPending;
    }
}
