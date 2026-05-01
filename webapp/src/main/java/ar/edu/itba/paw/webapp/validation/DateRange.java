package ar.edu.itba.paw.webapp.validation;

import java.time.LocalDate;

public interface DateRange {
    LocalDate getRangeFrom();
    LocalDate getRangeTo();
    String getRangeErrorField();
}
