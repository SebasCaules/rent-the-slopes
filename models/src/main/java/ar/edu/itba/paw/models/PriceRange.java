package ar.edu.itba.paw.models;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Immutable per-currency price bound used by the catalog filter. Either bound may be {@code null}:
 * a {@code null} {@code min} means "no lower bound" and a {@code null} {@code max} means "no upper
 * bound". An instance with both bounds {@code null} carries no constraint ({@link #isEmpty()}).
 */
public class PriceRange {

    private final BigDecimal min;
    private final BigDecimal max;

    public PriceRange(final BigDecimal min, final BigDecimal max) {
        this.min = min;
        this.max = max;
    }

    public Optional<BigDecimal> getMin() {
        return Optional.ofNullable(min);
    }

    public Optional<BigDecimal> getMax() {
        return Optional.ofNullable(max);
    }

    public boolean isEmpty() {
        return min == null && max == null;
    }
}
