package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.services.dto.PriceSegment;
import ar.edu.itba.paw.services.dto.RentPriceResult;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

public final class QuoteResponse {

    private final BigDecimal total;
    private final String currencySymbol;
    private final List<SegmentDto> segments;

    private QuoteResponse(final BigDecimal total, final String currencySymbol,
                          final List<SegmentDto> segments) {
        this.total = total;
        this.currencySymbol = currencySymbol;
        this.segments = segments;
    }

    public static QuoteResponse from(final RentPriceResult result) {
        final List<SegmentDto> segs = result.getSegments().stream()
                .map(SegmentDto::from)
                .collect(Collectors.toList());
        return new QuoteResponse(result.getTotal(),
                result.getCurrency().getSymbol(), segs);
    }

    public BigDecimal getTotal()          { return total; }
    public String getCurrencySymbol()     { return currencySymbol; }
    public List<SegmentDto> getSegments() { return segments; }

    public static final class SegmentDto {

        private final String from;
        private final String to;
        private final BigDecimal pricePerDay;
        private final long days;
        private final BigDecimal subtotal;

        private SegmentDto(final String from, final String to,
                           final BigDecimal pricePerDay, final long days,
                           final BigDecimal subtotal) {
            this.from = from;
            this.to = to;
            this.pricePerDay = pricePerDay;
            this.days = days;
            this.subtotal = subtotal;
        }

        static SegmentDto from(final PriceSegment s) {
            return new SegmentDto(s.getFrom().toString(), s.getTo().toString(),
                    s.getPricePerDay(), s.getDays(), s.getSubtotal());
        }

        public String getFrom()            { return from; }
        public String getTo()              { return to; }
        public BigDecimal getPricePerDay() { return pricePerDay; }
        public long getDays()              { return days; }
        public BigDecimal getSubtotal()    { return subtotal; }
    }
}
