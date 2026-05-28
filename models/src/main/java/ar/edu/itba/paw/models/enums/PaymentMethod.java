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
public enum PaymentMethod implements HasDisplayName {
    // The displayName is a fallback in Spanish only — JSPs must always prefer the i18n key
    // {@code enum.paymentMethod.upload} / {@code enum.paymentMethod.cash} via
    // {@code <spring:message>}, falling back to this value only when no key is configured.
    UPLOAD("Comprobante adjunto"),
    CASH("Pagado por afuera");

    private final String displayName;

    PaymentMethod(final String displayName) {
        this.displayName = displayName;
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }
}
