package ar.edu.itba.paw.models.enums;

/**
 * Payment methods a product offers, chosen per publication. Distinct from {@link PaymentMethod}
 * (UPLOAD/CASH), which records how a renter notified payment for a specific rent.
 *
 * <ul>
 *   <li>{@link #CASH} — cash only (coordinated outside the platform).</li>
 *   <li>{@link #BANK_TRANSFER} — bank transfer only; the provider needs a CBU.</li>
 *   <li>{@link #BOTH} — both cash and bank transfer; the provider needs a CBU.</li>
 * </ul>
 *
 * <p>There is no {@code NONE}: a product always offers at least one method. The mapping between the two
 * publish-form checkboxes (cash / bank transfer) and this enum lives here ({@link #of(boolean, boolean)})
 * so it is the single source of truth — not the controller or the JSP.
 */
public enum PaymentPreference implements HasMessageCode {
    CASH,
    BANK_TRANSFER,
    BOTH;

    public boolean acceptsCash() {
        return this == CASH || this == BOTH;
    }

    public boolean acceptsBankTransfer() {
        return this == BANK_TRANSFER || this == BOTH;
    }

    /**
     * Folds the two independent checkbox flags into the corresponding preference. At least one flag must
     * be true — the publish/edit form validator (@ValidProductPaymentMethods) guarantees it before this is
     * called; the exception is defense in depth for a tampered payload.
     */
    public static PaymentPreference of(final boolean cash, final boolean bankTransfer) {
        if (cash && bankTransfer) {
            return BOTH;
        }
        if (cash) {
            return CASH;
        }
        if (bankTransfer) {
            return BANK_TRANSFER;
        }
        throw new IllegalArgumentException("a product must offer at least one payment method");
    }

    @Override
    public String getMessageCode() {
        return "enum.payment-preference." + name().toLowerCase();
    }
}
