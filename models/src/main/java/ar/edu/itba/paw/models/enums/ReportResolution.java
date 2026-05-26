package ar.edu.itba.paw.models.enums;

public enum ReportResolution implements HasDisplayName {
    NO_ACTION,
    PRODUCT_PAUSED,
    PRODUCT_DELETED,
    USER_DEACTIVATED;

    @Override
    public String getDisplayName() {
        // Resolved via messages.properties using key "report.resolution." + name().
        return name();
    }
}
