package ar.edu.itba.paw.webapp.form;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface SpecialPriceEntry {
    LocalDate getPriceFrom();
    LocalDate getPriceTo();
    BigDecimal getAmount();
}
