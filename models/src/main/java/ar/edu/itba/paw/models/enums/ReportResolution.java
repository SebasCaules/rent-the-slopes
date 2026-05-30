package ar.edu.itba.paw.models.enums;

public enum ReportResolution implements HasMessageCode {
    NO_ACTION,
    PRODUCT_PAUSED,
    PRODUCT_DELETED,
    USER_DEACTIVATED;

    public String getMessageCode() {
        return "report.resolution." + name();
    }
}
