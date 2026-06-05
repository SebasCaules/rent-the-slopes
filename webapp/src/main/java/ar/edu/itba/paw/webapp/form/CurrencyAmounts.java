package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.Currency;

import javax.validation.constraints.Positive;
import java.math.BigDecimal;

/**
 * Holds one price amount per currency, bound from the {@code minPrice.<slug>} / {@code maxPrice.<slug>}
 * GET params (e.g. {@code minPrice.usd} maps to {@link #getUsd()}). Each amount must be positive; a
 * blank input binds to {@code null} ("no bound"). Used by {@link CatalogPriceRangeForm}.
 */
public class CurrencyAmounts {

    @Positive(message = "{catalog.priceRange.invalidNumber}")
    private BigDecimal usd;

    @Positive(message = "{catalog.priceRange.invalidNumber}")
    private BigDecimal ars;

    @Positive(message = "{catalog.priceRange.invalidNumber}")
    private BigDecimal eur;

    public BigDecimal getUsd() { return usd; }
    public void setUsd(final BigDecimal usd) { this.usd = usd; }

    public BigDecimal getArs() { return ars; }
    public void setArs(final BigDecimal ars) { this.ars = ars; }

    public BigDecimal getEur() { return eur; }
    public void setEur(final BigDecimal eur) { this.eur = eur; }

    public BigDecimal get(final Currency currency) {
        switch (currency) {
            case USD: return usd;
            case ARS: return ars;
            case EUR: return eur;
            default:  return null;
        }
    }
}
