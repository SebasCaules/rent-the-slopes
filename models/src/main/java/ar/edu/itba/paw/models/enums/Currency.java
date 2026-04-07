package ar.edu.itba.paw.models.enums;

public enum Currency {
    USD("USD $"), ARS("ARS $"), EUR("EUR €");

    private final String symbol;

    Currency(String symbol) { this.symbol = symbol; }
    public String getSymbol() { return symbol; }
}
