package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public class Price {

    private final Long id;
    private final LocalDate priceFrom;
    private final LocalDate priceTo;
    private final Long productId;
    private final BigDecimal amount;
    private final Currency currency;
    private final Instant insertedAt;
    private final boolean isSpecial;

    public Price(final Long id, final Long productId, final BigDecimal amount, final Currency currency,
                 final LocalDate priceFrom, final LocalDate priceTo, final Instant insertedAt,
                 final boolean isSpecial) {
        this.id = id;
        this.priceFrom = priceFrom;
        this.priceTo = priceTo;
        this.productId = productId;
        this.amount = amount;
        this.currency = currency;
        this.insertedAt = insertedAt;
        this.isSpecial = isSpecial;
    }

    public Long getId() { return id; }
    public LocalDate getPriceFrom() { return priceFrom; }
    public LocalDate getPriceTo() { return priceTo; }
    public Long getProductId() { return productId; }
    public BigDecimal getAmount() { return amount; }
    public Currency getCurrency() { return currency; }
    public Instant getInsertedAt() { return insertedAt; }
    public boolean isSpecial() { return isSpecial; }
}
