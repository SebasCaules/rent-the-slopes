package ar.edu.itba.paw.models.enums;

public enum RentStatus {
    PENDING, APPROVED, REJECTED, CANCELLED;

    public String getDisplayName() {
        switch (this) {
            case PENDING: return "Pendiente";
            case APPROVED: return "Aprobado";
            case REJECTED: return "Rechazado";
            case CANCELLED: return "Cancelado";
            default: throw new IllegalArgumentException("Unknown rent status: " + this);
        }
    }
}