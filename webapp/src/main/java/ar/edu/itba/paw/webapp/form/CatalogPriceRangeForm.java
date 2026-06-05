package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.webapp.validation.PriceRangeBounds;
import ar.edu.itba.paw.webapp.validation.annotations.ValidPriceRange;

import javax.validation.Valid;
import java.math.BigDecimal;

/**
 * Catalog per-currency price-range filter, bound from the {@code minPrice.<slug>} / {@code maxPrice.<slug>}
 * GET params (e.g. {@code minPrice.usd} binds to {@code minPrice.usd} here). {@code @Positive} on each
 * amount and the class-level {@link ValidPriceRange} (min &le; max per currency) are enforced via
 * {@code @Valid} in the controller — mirroring {@link CatalogDateRangeForm}.
 */
@ValidPriceRange
public class CatalogPriceRangeForm implements PriceRangeBounds {

    @Valid
    private final CurrencyAmounts minPrice = new CurrencyAmounts();

    @Valid
    private final CurrencyAmounts maxPrice = new CurrencyAmounts();

    public CurrencyAmounts getMinPrice() { return minPrice; }

    public CurrencyAmounts getMaxPrice() { return maxPrice; }

    @Override
    public BigDecimal getMin(final Currency currency) { return minPrice.get(currency); }

    @Override
    public BigDecimal getMax(final Currency currency) { return maxPrice.get(currency); }
}
