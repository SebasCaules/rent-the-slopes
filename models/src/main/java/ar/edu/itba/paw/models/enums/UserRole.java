package ar.edu.itba.paw.models.enums;

public enum UserRole implements HasMessageCode {
    USER,
    ADMIN;

    public String getAuthority() {
        return "ROLE_" + name();
    }

    @Override
    public String getMessageCode() {
        return "enum.user-role." + name().toLowerCase();
    }

    public static UserRole fromAuthority(final String authority) {
        if (authority == null || !authority.startsWith("ROLE_")) {
            throw new IllegalArgumentException("Invalid role authority: " + authority);
        }
        return UserRole.valueOf(authority.substring("ROLE_".length()));
    }
}
