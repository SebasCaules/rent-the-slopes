package ar.edu.itba.paw.models.enums;

public enum LocationStatus implements HasMessageCode {
    ACTIVE,
    PENDING,
    REJECTED;

    public String getMessageCode() {
        return "enum.location-status." + name().toLowerCase();
    }
}
