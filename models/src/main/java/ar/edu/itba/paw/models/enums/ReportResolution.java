package ar.edu.itba.paw.models.enums;

public enum ReportResolution implements HasMessageCode {
    NO_ACTION,
    PRODUCT_PAUSED,
    PRODUCT_DELETED,
    USER_DEACTIVATED,
    // Auto-applied (never admin-selectable) when a product's own provider deletes it: every
    // pending report on that product is concluded with this resolution. See adminSelectable().
    PROVIDER_DELETED_PRODUCT;

    public String getMessageCode() {
        return "report.resolution." + name();
    }

    /**
     * Resolutions an admin may pick manually in the resolve form. {@link #PROVIDER_DELETED_PRODUCT}
     * is auto-applied when the provider deletes the product and is never admin-selectable, so it is
     * excluded here to keep it out of the dropdown.
     */
    public static ReportResolution[] adminSelectable() {
        return new ReportResolution[]{ NO_ACTION, PRODUCT_PAUSED, PRODUCT_DELETED, USER_DEACTIVATED };
    }
}
