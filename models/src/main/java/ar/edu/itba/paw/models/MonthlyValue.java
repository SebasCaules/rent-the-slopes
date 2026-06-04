package ar.edu.itba.paw.models;

import java.time.YearMonth;

public final class MonthlyValue<T> {

    private final YearMonth month;
    private final T value;
    // 0..100; pre-computed by ProductStatistics as (value / maxValue) * 100
    // so the JSP can set bar height directly: style="height: ${entry.barHeightPercent}%"
    // without any arithmetic in the template
    private final int barHeightPercent;

    public MonthlyValue(final YearMonth month, final T value, final int barHeightPercent) {
        this.month = month;
        this.value = value;
        this.barHeightPercent = barHeightPercent;
    }

    public YearMonth getMonth() { return month; }
    public T getValue() { return value; }
    public int getBarHeightPercent() { return barHeightPercent; }
}
