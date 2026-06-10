package ar.edu.itba.paw.models.enums;

public enum ReportReason implements HasMessageCode {
    INAPPROPRIATE_CONTENT,
    FRAUDULENT_LISTING,
    MISLEADING_INFO,
    PROHIBITED_ITEM,
    SPAM_DUPLICATE,
    OTHER;

    @Override
    public String getMessageCode() {
        return "report.reason." + name();
    }
}
