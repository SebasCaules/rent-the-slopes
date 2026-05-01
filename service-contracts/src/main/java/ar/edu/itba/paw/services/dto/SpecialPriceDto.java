package ar.edu.itba.paw.services.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class SpecialPriceDto {

    private final BigDecimal amount;
    private final LocalDate priceFrom;
    private final LocalDate priceTo;

    public SpecialPriceDto(final BigDecimal amount, final LocalDate priceFrom, final LocalDate priceTo) {
        this.amount = amount;
        this.priceFrom = priceFrom;
        this.priceTo = priceTo;
    }

    public BigDecimal getAmount() { return amount; }
    public LocalDate getPriceFrom() { return priceFrom; }
    public LocalDate getPriceTo() { return priceTo; }
}
