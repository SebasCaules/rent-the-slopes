package ar.edu.itba.paw.models.enums;

public enum Category {
    JACKET, PANTS, GLOVES, HELMET, GOGGLES, BOOTS;

    public String getDisplayName() {
        switch (this) {
            case JACKET: return "Campera";
            case PANTS: return "Pantalón";
            case GLOVES: return "Guantes";
            case HELMET: return "Casco";
            case GOGGLES: return "Antiparras";
            case BOOTS: return "Botas";
            default: throw new IllegalArgumentException("Unknown category: " + this);
        }
    }
}
