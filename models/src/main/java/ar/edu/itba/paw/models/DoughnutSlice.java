package ar.edu.itba.paw.models;

// Each instance represents one arc of an SVG doughnut chart.
//
// The chart is drawn by stacking multiple <circle> elements, each styled with:
//   stroke-dasharray:  "${dashLength} ${dashGap}"  → paints only this slice's arc
//   stroke-dashoffset: "${dashOffset}"             → positions the arc start after the previous slice
//
// The SVG circle uses radius 40, so the circumference is C = 2π × 40 ≈ 251.33.
//   dashLength = (percent / 100) × C
//   dashGap    = C − dashLength
//   dashOffset = C − (sum of all preceding slices' dashLengths)
//
// All three values are pre-computed by ProductStatistics so the JSP contains no arithmetic.
public final class DoughnutSlice {

    private final String label;       // i18n message code, e.g. "productStats.doughnut.active" — the view resolves it via <spring:message>
    private final long count;         // raw count for this status
    private final double percent;     // count / totalRents * 100
    private final double dashLength;  // (percent / 100) * C — arc length for stroke-dasharray
    private final double dashGap;     // C − dashLength — gap length for stroke-dasharray
    private final double dashOffset;  // C − cumulative dashLength so far — positions the arc start
    private final String cssClass;    // e.g. "doughnut-slice--accepted", used for slice colour

    public DoughnutSlice(final String label, final long count, final double percent,
                         final double dashLength, final double dashGap, final double dashOffset,
                         final String cssClass) {
        this.label = label;
        this.count = count;
        this.percent = percent;
        this.dashLength = dashLength;
        this.dashGap = dashGap;
        this.dashOffset = dashOffset;
        this.cssClass = cssClass;
    }

    public String getLabel() { return label; }
    public long getCount() { return count; }
    public double getPercent() { return percent; }
    public double getDashLength() { return dashLength; }
    public double getDashGap() { return dashGap; }
    public double getDashOffset() { return dashOffset; }
    public String getCssClass() { return cssClass; }
}
