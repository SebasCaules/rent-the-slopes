package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.models.Price;

public final class SpecialPriceView {

    private final String from;
    private final String to;
    private final String amount;

    public SpecialPriceView(final Price price) {
        this.from   = price.getPriceFrom().toString();
        this.to     = price.getPriceTo().toString();
        this.amount = price.getAmount().toPlainString();
    }

    public String getFrom()   { return from; }
    public String getTo()     { return to; }
    public String getAmount() { return amount; }
}
