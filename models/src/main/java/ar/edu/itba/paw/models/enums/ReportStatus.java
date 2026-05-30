package ar.edu.itba.paw.models.enums;

public enum ReportStatus {
    PENDING,
    RESOLVED,
    REJECTED;

    public String getMessageCode() {
        return "report.status." + name();
    }
}
