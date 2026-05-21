package ar.edu.itba.paw.persistence.dto;

import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;

public final class TotalPriceSummary {

    private final long productId;
    private final BigDecimal total;
    private final Currency currency;

    public TotalPriceSummary(final long productId, final BigDecimal total, final Currency currency) {
        this.productId = productId;
        this.total = total;
        this.currency = currency;
    }

    public long getProductId() { return productId; }
    public BigDecimal getTotal() { return total; }
    public Currency getCurrency() { return currency; }
}
