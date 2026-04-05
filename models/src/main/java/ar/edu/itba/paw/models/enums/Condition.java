package ar.edu.itba.paw.models.enums;

public enum Condition {
    NEW, LIKE_NEW, GOOD, FAIR, POOR;

    public String getDisplayName() {
        switch (this) {
            case NEW: return "Nuevo";
            case LIKE_NEW: return "Como nuevo";
            case GOOD: return "Bueno";
            case FAIR: return "Regular";
            case POOR: return "Malo";
            default: throw new IllegalArgumentException("Unknown condition: " + this);
        }
    }
}
