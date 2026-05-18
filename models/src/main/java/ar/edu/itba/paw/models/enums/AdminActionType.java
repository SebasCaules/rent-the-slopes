package ar.edu.itba.paw.models.enums;

public enum AdminActionType implements HasDisplayName {
    USER_DEACTIVATED,
    USER_REACTIVATED,
    USER_PROMOTED,
    USER_DEMOTED,
    PRODUCT_PAUSED,
    PRODUCT_RESUMED,
    PRODUCT_DELETED,
    REPORT_RESOLVED,
    REPORT_REJECTED;

    @Override
    public String getDisplayName() {
        // Resolved via messages.properties using key "admin.action.type." + name().
        return name();
    }
}
