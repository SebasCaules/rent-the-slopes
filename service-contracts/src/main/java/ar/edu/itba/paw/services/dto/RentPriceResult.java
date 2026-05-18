package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

public final class RentPriceResult {

    private final BigDecimal total;
    private final Currency currency;
    private final List<PriceSegment> segments;

    public RentPriceResult(final BigDecimal total, final Currency currency,
                           final List<PriceSegment> segments) {
        this.total = total;
        this.currency = currency;
        this.segments = Collections.unmodifiableList(segments);
    }

    public RentPriceResult(final BigDecimal total, final Currency currency) {
        this(total, currency, Collections.emptyList());
    }

    public BigDecimal getTotal()            { return total; }
    public Currency getCurrency()           { return currency; }
    public List<PriceSegment> getSegments() { return segments; }
}
