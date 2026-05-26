package ar.edu.itba.paw.models.enums;

public enum ReportReason implements HasDisplayName {
    INAPPROPRIATE_CONTENT,
    FRAUDULENT_LISTING,
    MISLEADING_INFO,
    PROHIBITED_ITEM,
    SPAM_DUPLICATE,
    OTHER;

    @Override
    public String getDisplayName() {
        // Resolved via messages.properties using key "report.reason." + name().
        return name();
    }
}
