package ar.edu.itba.paw.models.enums;

public enum AdminActionTargetType implements HasMessageCode {
    USER,
    PRODUCT,
    REPORT;

    @Override
    public String getMessageCode() {
        return "enum.admin-action-target-type." + name().toLowerCase();
    }
}
