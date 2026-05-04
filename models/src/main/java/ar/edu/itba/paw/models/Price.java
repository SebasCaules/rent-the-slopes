package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

public class Price {

    private final Long id;
    private final LocalDate priceFrom;
    private final LocalDate priceTo;
    private final Long productId;
    private final BigDecimal amount;
    private final Currency currency;
    private final Instant insertedAt;

    public Price(final Long id, final Long productId, final BigDecimal amount, final Currency currency,
                 final LocalDate priceFrom, final LocalDate priceTo, final Instant insertedAt) {
        this.id = id;
        this.priceFrom = priceFrom;
        this.priceTo = priceTo;
        this.productId = productId;
        this.amount = amount;
        this.currency = currency;
        this.insertedAt = insertedAt;
    }

    public Long getId() { return id; }
    public LocalDate getPriceFrom() { return priceFrom; }
    public LocalDate getPriceTo() { return priceTo; }
    public Long getProductId() { return productId; }
    public BigDecimal getAmount() { return amount; }
    public Currency getCurrency() { return currency; }
    public Instant getInsertedAt() { return insertedAt; }
    public boolean isSpecial() { return priceTo != null; }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Price)) return false;
        final Price other = (Price) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Price{id=" + id + ", productId=" + productId + ", amount=" + amount + ", currency=" + currency
                + ", priceFrom=" + priceFrom + ", priceTo=" + priceTo + "}";
    }
}
