package ar.edu.itba.paw.models.enums;

public enum UserRole implements HasDisplayName {
    USER,
    ADMIN;

    public String getAuthority() {
        return "ROLE_" + name();
    }

    public static UserRole fromAuthority(final String authority) {
        if (authority == null || !authority.startsWith("ROLE_")) {
            throw new IllegalArgumentException("Invalid role authority: " + authority);
        }
        return UserRole.valueOf(authority.substring("ROLE_".length()));
    }

    @Override
    public String getDisplayName() {
        switch (this) {
            case USER:  return "Usuario";
            case ADMIN: return "Administrador";
            default: throw new IllegalStateException("Unmapped role: " + this);
        }
    }
}
