package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.DateRange;
import ar.edu.itba.paw.webapp.validation.annotations.FutureOrPresentDate;
import ar.edu.itba.paw.webapp.validation.annotations.ValidDateRange;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;

@ValidDateRange
public class PauseForm implements DateRange {

    @NotNull
    @FutureOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate pauseFrom;

    @NotNull
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate pauseTo;

    public LocalDate getPauseFrom() { return pauseFrom; }
    public void setPauseFrom(final LocalDate pauseFrom) { this.pauseFrom = pauseFrom; }

    public LocalDate getPauseTo() { return pauseTo; }
    public void setPauseTo(final LocalDate pauseTo) { this.pauseTo = pauseTo; }

    @Override public LocalDate getRangeFrom() { return pauseFrom; }
    @Override public LocalDate getRangeTo()   { return pauseTo; }
    @Override public String getRangeErrorField() { return "pauseTo"; }
}
