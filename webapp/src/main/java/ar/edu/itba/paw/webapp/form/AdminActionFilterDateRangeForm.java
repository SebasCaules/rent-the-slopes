package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.DateRange;
import ar.edu.itba.paw.webapp.validation.annotations.PastOrPresentDate;
import ar.edu.itba.paw.webapp.validation.annotations.ValidDateRange;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@ValidDateRange
public class AdminActionFilterDateRangeForm implements DateRange {

    @PastOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate fromDate;

    @PastOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate toDate;

    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(final LocalDate fromDate) { this.fromDate = fromDate; }

    public LocalDate getToDate() { return toDate; }
    public void setToDate(final LocalDate toDate) { this.toDate = toDate; }

    @Override public LocalDate getRangeFrom()       { return fromDate; }
    @Override public LocalDate getRangeTo()         { return toDate; }
    @Override public String    getRangeErrorField() { return "toDate"; }

    // The actions filter covers a closed, inclusive interval (createdAt between fromDate 00:00 and
    // toDate 23:59), so filtering a single day with fromDate == toDate is valid.
    @Override public boolean   allowsSameDay()      { return true; }
}
