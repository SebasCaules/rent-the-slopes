package ar.edu.itba.paw.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import ar.edu.itba.paw.models.enums.Currency;

public class Price {

    private final Long id;
    private final LocalDate priceFrom;
    private final LocalDate priceTo;
    private final Long productId;
    private final BigDecimal amount;
    private final Currency currency;

    public Price(Long id, Long productId, BigDecimal amount, Currency currency, LocalDate priceFrom, LocalDate priceTo) {
        this.id = id;
        this.priceFrom = priceFrom;
        this.priceTo = priceTo;
        this.productId = productId;
        this.amount = amount;
        this.currency = currency;
    }

    public Long getId() { return id; }
    public LocalDate getPriceFrom() { return priceFrom; }
    public LocalDate getPriceTo() { return priceTo; }
    public Long getProductId() { return productId; }
    public BigDecimal getAmount() { return amount; }
    public Currency getCurrency() { return currency; }
}
