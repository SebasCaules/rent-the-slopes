package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;

public final class RentPriceResult {

    private final BigDecimal total;
    private final Currency currency;

    public RentPriceResult(final BigDecimal total, final Currency currency) {
        this.total = total;
        this.currency = currency;
    }

    public BigDecimal getTotal()  { return total; }
    public Currency getCurrency() { return currency; }
}
