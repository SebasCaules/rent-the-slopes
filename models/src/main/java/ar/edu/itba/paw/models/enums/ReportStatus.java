package ar.edu.itba.paw.models.enums;

public enum ReportStatus implements HasMessageCode {
    PENDING,
    RESOLVED,
    REJECTED;

    public String getMessageCode() {
        return "report.status." + name();
    }
}
