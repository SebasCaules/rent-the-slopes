package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.models.Price;

public final class ProductPriceView {
    private final long id;
    private final String amount;
    private final String currency;
    private final String from;
    private final String to;
    private final String insertedAt;

    public ProductPriceView(final Price price) {
        this.id = price.getId();
        this.amount = price.getAmount().toPlainString();
        this.currency = price.getCurrency().name();
        this.from = price.getPriceFrom() != null ? price.getPriceFrom().toString() : null;
        this.to = price.getPriceTo() != null ? price.getPriceTo().toString() : null;
        this.insertedAt = price.getInsertedAt() != null ? price.getInsertedAt().toString() : null;
    }

    public long getId() { return id; }
    public String getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public String getFrom() { return from; }
    public String getTo() { return to; }
    public String getInsertedAt() { return insertedAt; }
}
