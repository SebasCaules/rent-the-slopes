package ar.edu.itba.paw.services.exceptions;

public class CurrentPriceNotFoundException extends RuntimeException {
    public CurrentPriceNotFoundException(final Long productId) {
        super("Current price not found for product " + productId);
    }
}

