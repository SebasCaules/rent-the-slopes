package ar.edu.itba.paw.models.enums;

public enum ReportStatus implements HasDisplayName {
    PENDING,
    RESOLVED,
    REJECTED;

    @Override
    public String getDisplayName() {
        // Resolved via messages.properties using key "report.status." + name().
        return name();
    }
}
