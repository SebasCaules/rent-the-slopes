package ar.edu.itba.paw.services.exceptions;

/**
 * Thrown when a provider attempts to approve a rent without having configured a CBU.
 * Without a CBU the renter has no way to transfer the payment, so approval would
 * leave the rent in a deadlock state where the only way out is cancellation.
 */
public class ProviderCbuRequiredException extends RuntimeException {
    public ProviderCbuRequiredException(final Long providerId) {
        super("Provider " + providerId + " must configure a CBU before approving rents");
    }
}
