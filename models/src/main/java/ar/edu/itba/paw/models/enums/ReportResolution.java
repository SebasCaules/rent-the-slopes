package ar.edu.itba.paw.models.enums;

import java.util.Arrays;

public enum ReportResolution implements HasMessageCode {
    NO_ACTION,
    PRODUCT_PAUSED,
    PRODUCT_DELETED,
    USER_DEACTIVATED,
    // Auto-applied (never admin-selectable) when a product's own provider deletes it: every
    // pending report on that product is concluded with this resolution. See adminSelectable().
    PROVIDER_DELETED_PRODUCT;

    @Override
    public String getMessageCode() {
        return "report.resolution." + name();
    }

    // The single source of truth for "an admin may apply this resolution manually". Currently the
    // only auto-only resolution is PROVIDER_DELETED_PRODUCT (set when the provider deletes the
    // product). Shared by the dropdown (adminSelectable()), the form validator
    // (@AdminSelectableResolution) and the service guards (ReportServiceImpl.resolveReport /
    // bulkResolveProductReports) so a forged POST can never apply an auto-only resolution.
    public boolean isAdminSelectable() {
        return this != PROVIDER_DELETED_PRODUCT;
    }

    /**
     * Resolutions an admin may pick manually in the resolve form, derived from
     * {@link #isAdminSelectable()} so the dropdown and the validation rule can never drift.
     */
    public static ReportResolution[] adminSelectable() {
        return Arrays.stream(values())
                .filter(ReportResolution::isAdminSelectable)
                .toArray(ReportResolution[]::new);
    }
}
