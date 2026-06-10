package ar.edu.itba.paw.models.enums;

/**
 * Method through which the renter notified payment for a rent.
 *
 * <ul>
 *   <li>{@link #UPLOAD} — renter uploaded an image/PDF as proof of bank transfer (default flow).</li>
 *   <li>{@link #CASH} — renter and provider coordinated the payment outside the platform
 *       (typically because the provider had not configured a CBU). The renter declared
 *       the payment as already made; no proof image is stored.</li>
 * </ul>
 */
public enum PaymentMethod implements HasMessageCode {
    UPLOAD,
    CASH;

    @Override
    public String getMessageCode() {
        return "enum.payment-method." + name().toLowerCase();
    }
}
