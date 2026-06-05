package ar.edu.itba.paw.webapp.validation;

import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;

/**
 * Contract a catalog form implements so {@code PriceRangeValidator} can check, per currency, that the
 * lower price bound does not exceed the upper one — without being coupled to a concrete form class
 * (mirrors how {@link DateRange} decouples the date-range validator).
 *
 * <p>A {@code null} bound means "no bound", so a currency with a missing min or max is never in conflict.
 */
public interface PriceRangeBounds {

    BigDecimal getMin(Currency currency);

    BigDecimal getMax(Currency currency);
}
