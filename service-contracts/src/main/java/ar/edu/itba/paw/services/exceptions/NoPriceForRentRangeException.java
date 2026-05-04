package ar.edu.itba.paw.services.exceptions;

import java.time.LocalDate;

public class NoPriceForRentRangeException extends RuntimeException {
    public NoPriceForRentRangeException(final Long productId, final LocalDate startDate, final LocalDate endDate) {
        super("Product " + productId + " has no effective price for rent range [" + startDate + ", " + endDate + "]");
    }
}
