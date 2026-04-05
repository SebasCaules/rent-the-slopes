package ar.edu.itba.paw.models.enums;

public enum Location {
    BARILOCHE, SAN_MARTIN, MENDOZA, USHUAIA;

    public String getDisplayName() {
        switch (this) {
            case BARILOCHE: return "Bariloche";
            case SAN_MARTIN: return "San Martín de los Andes";
            case MENDOZA: return "Mendoza";
            case USHUAIA: return "Ushuaia";
            default: throw new IllegalArgumentException("Unknown location: " + this);
        }
    }
}
