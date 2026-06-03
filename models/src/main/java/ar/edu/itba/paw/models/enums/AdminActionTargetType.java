package ar.edu.itba.paw.models.enums;

public enum AdminActionTargetType implements HasMessageCode {
    USER,
    PRODUCT,
    REPORT;

    @Override
    public String getMessageCode() {
        return "admin.action.target-type." + name();
    }
}
