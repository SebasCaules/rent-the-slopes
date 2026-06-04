package ar.edu.itba.paw.persistence.dto;

import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;

/**
 * Per-product rent total computed in SQL for a date range, used to hydrate the catalog card's
 * {@code rentTotal}. Carries only the aggregate the card needs (total amount + currency); it does
 * NOT carry the day-by-day segment breakdown (that lives in the {@code /quote} single-product flow).
 *
 * Lives in {@code persistence-contracts} because it is the return shape of a DAO method;
 * it cannot reuse {@code services.dto.RentPriceResult} without inverting the module dependency.
 */
public final class RentTotalSummary {

    private final long productId;
    private final BigDecimal total;
    private final Currency currency;

    public RentTotalSummary(final long productId, final BigDecimal total, final Currency currency) {
        this.productId = productId;
        this.total = total;
        this.currency = currency;
    }

    public long getProductId()    { return productId; }
    public BigDecimal getTotal()  { return total; }
    public Currency getCurrency() { return currency; }
}
