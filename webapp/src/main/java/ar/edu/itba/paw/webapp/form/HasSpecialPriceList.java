package ar.edu.itba.paw.webapp.form;

import java.math.BigDecimal;
import java.util.List;

public interface HasSpecialPriceList {
    BigDecimal getPrice();
    List<? extends SpecialPriceEntry> getSpecialPriceEntries();
}
