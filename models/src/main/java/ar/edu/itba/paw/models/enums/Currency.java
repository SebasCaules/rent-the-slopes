package ar.edu.itba.paw.models.enums;

public enum Currency {
    USD("$"), ARS("$"), EUR("€");

    private final String symbol;

    Currency(String symbol) { this.symbol = symbol; }
    public String getSymbol() { return symbol; }
}
