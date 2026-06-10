package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.DateRange;
import ar.edu.itba.paw.webapp.validation.PauseOverlapTarget;
import ar.edu.itba.paw.webapp.validation.annotations.FutureOrPresentDate;
import ar.edu.itba.paw.webapp.validation.annotations.NonOverlappingPause;
import ar.edu.itba.paw.webapp.validation.annotations.ValidDateRange;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;

@ValidDateRange
@NonOverlappingPause
public class PauseForm implements DateRange, PauseOverlapTarget {

    // Server-supplied context: the controller sets it from the path and disallows binding it from the
    // request (@InitBinder). Read by @NonOverlappingPause; never user input, so no validation here.
    private Long productId;

    @NotNull
    @FutureOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate pauseFrom;

    @NotNull
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate pauseTo;

    @Override public Long getProductId() { return productId; }
    public void setProductId(final Long productId) { this.productId = productId; }

    @Override public LocalDate getPauseFrom() { return pauseFrom; }
    public void setPauseFrom(final LocalDate pauseFrom) { this.pauseFrom = pauseFrom; }

    @Override public LocalDate getPauseTo() { return pauseTo; }
    public void setPauseTo(final LocalDate pauseTo) { this.pauseTo = pauseTo; }

    @Override public LocalDate getRangeFrom() { return pauseFrom; }
    @Override public LocalDate getRangeTo()   { return pauseTo; }
    @Override public String getRangeErrorField() { return "pauseTo"; }
}
