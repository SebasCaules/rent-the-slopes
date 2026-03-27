package ar.edu.itba.paw.models;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class Price {

    private final UUID id;
    private final LocalDate priceFrom;
    private final LocalDate priceTo;
    private final UUID productId;
    private final BigDecimal amount;

    public Price(UUID id, LocalDate priceFrom, LocalDate priceTo, UUID productId, BigDecimal amount) {
        this.id = id;
        this.priceFrom = priceFrom;
        this.priceTo = priceTo;
        this.productId = productId;
        this.amount = amount;
    }

    public UUID getId() { return id; }
    public LocalDate getPriceFrom() { return priceFrom; }
    public LocalDate getPriceTo() { return priceTo; }
    public UUID getProductId() { return productId; }
    public BigDecimal getAmount() { return amount; }
}
