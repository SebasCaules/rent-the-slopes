package ar.edu.itba.paw.services.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class PriceSegment {

    private final LocalDate from;
    private final LocalDate to;
    private final BigDecimal pricePerDay;
    private final long days;
    private final BigDecimal subtotal;

    public PriceSegment(final LocalDate from, final LocalDate to,
                        final BigDecimal pricePerDay, final long days,
                        final BigDecimal subtotal) {
        this.from = from;
        this.to = to;
        this.pricePerDay = pricePerDay;
        this.days = days;
        this.subtotal = subtotal;
    }

    public LocalDate getFrom()          { return from; }
    public LocalDate getTo()            { return to; }
    public BigDecimal getPricePerDay()  { return pricePerDay; }
    public long getDays()               { return days; }
    public BigDecimal getSubtotal()     { return subtotal; }
}
