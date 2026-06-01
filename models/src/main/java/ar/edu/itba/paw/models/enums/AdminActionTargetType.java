package ar.edu.itba.paw.models.enums;

public enum AdminActionTargetType implements HasMessageCode {
    USER("User"),
    PRODUCT("Product"),
    REPORT("Report");

    private final String displayName;

    AdminActionTargetType(final String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String getMessageCode() {
        return "admin.action.target-type." + name();
    }
}
