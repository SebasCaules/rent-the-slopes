package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.services.dto.SpecialPriceDto;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * JSON shape consumed by the calendar JS (calendar-shared.js / calendar.tag /
 * availability-calendar.tag) to render the per-day price labels: {from, to, amount}.
 *
 * The list is built from {@link SpecialPriceDto}, the server-resolved special prices
 * (deduped, tombstone-filtered, precedence already applied by {@code Price.EFFECTIVE_ORDER}
 * in the service layer). The JS does NOT decide which price applies — it only renders the
 * override segment that covers a date, falling back to the product's default price for
 * display. The "special overrides default" decision is owned by the service layer (SSOT).
 */
public final class SpecialPriceRangeJson {

    private final String from;
    private final String to;
    private final String amount;

    private SpecialPriceRangeJson(final String from, final String to, final String amount) {
        this.from = from;
        this.to = to;
        this.amount = amount;
    }

    public static List<SpecialPriceRangeJson> listFrom(final List<SpecialPriceDto> specials) {
        if (specials == null || specials.isEmpty()) {
            return Collections.emptyList();
        }
        return specials.stream()
                .map(sp -> new SpecialPriceRangeJson(
                        sp.getPriceFrom().toString(),
                        sp.getPriceTo().toString(),
                        sp.getAmount().toPlainString()))
                .collect(Collectors.toList());
    }

    public String getFrom()   { return from; }
    public String getTo()     { return to; }
    public String getAmount() { return amount; }
}
