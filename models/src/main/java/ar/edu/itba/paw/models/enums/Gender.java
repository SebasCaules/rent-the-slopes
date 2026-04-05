package ar.edu.itba.paw.models.enums;

public enum Gender {
    MEN, WOMEN, UNISEX;

    public String getDisplayName() {
        switch (this) {
            case MEN: return "Hombres";
            case WOMEN: return "Mujeres";
            case UNISEX: return "Unisex";
            default: throw new IllegalArgumentException("Unknown gender: " + this);
        }
    }
}
