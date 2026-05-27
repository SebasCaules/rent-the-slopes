package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.DateRange;
import ar.edu.itba.paw.webapp.validation.annotations.FutureOrPresentDate;
import ar.edu.itba.paw.webapp.validation.annotations.ValidDateRange;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@ValidDateRange
public class CatalogDateRangeForm implements DateRange {

    @FutureOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateFrom;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateTo;

    public LocalDate getDateFrom() { return dateFrom; }
    public void setDateFrom(final LocalDate dateFrom) { this.dateFrom = dateFrom; }

    public LocalDate getDateTo() { return dateTo; }
    public void setDateTo(final LocalDate dateTo) { this.dateTo = dateTo; }

    @Override public LocalDate getRangeFrom()     { return dateFrom; }
    @Override public LocalDate getRangeTo()       { return dateTo; }
    @Override public String    getRangeErrorField() { return "dateTo"; }
}
