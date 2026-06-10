package ar.edu.itba.paw.models.enums;

public enum ReportStatus implements HasMessageCode {
    PENDING,
    RESOLVED,
    REJECTED;

    @Override
    public String getMessageCode() {
        return "report.status." + name();
    }
}
