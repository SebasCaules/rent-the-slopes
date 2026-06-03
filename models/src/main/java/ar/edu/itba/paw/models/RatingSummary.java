package ar.edu.itba.paw.models;

import java.util.Objects;

/**
 * Immutable per-product review summary: the average rating and the number of reviews.
 *
 * <p>This is the bulk-computed equivalent of the {@code rating}/{@code ratingCount} pair that used
 * to be mapped as two correlated {@code @Formula} subqueries on {@link Product}. The values are still
 * computed live (never stored / denormalized) — the only change is that they are aggregated once per
 * page for a batch of product ids instead of once per row. A product with no reviews is represented
 * by {@code new RatingSummary(0.0, 0)} (mirroring the old {@code COALESCE(..., 0)} behavior), not by
 * a null instance.</p>
 */
public class RatingSummary {

    private final double average;
    private final long count;

    public RatingSummary(final double average, final long count) {
        this.average = average;
        this.count = count;
    }

    public double getAverage() { return average; }
    public long getCount()     { return count; }

    @Override
    public boolean equals(final Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof RatingSummary)) {
            return false;
        }
        final RatingSummary other = (RatingSummary) o;
        return Double.compare(average, other.average) == 0 && count == other.count;
    }

    @Override
    public int hashCode() {
        return Objects.hash(average, count);
    }

    @Override
    public String toString() {
        return "RatingSummary{average=" + average + ", count=" + count + "}";
    }
}
