package ar.edu.itba.paw.models.enums;

public enum LocationStatus implements HasMessageCode {
    ACTIVE,
    PENDING,
    REJECTED;

    @Override
    public String getMessageCode() {
        return "enum.location-status." + name().toLowerCase();
    }
}
