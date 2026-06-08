package ar.edu.itba.paw.webapp.validation;

/**
 * Contract a publish/edit product form implements so {@code ProductPaymentMethodsValidator} can enforce
 * the payment-method rules without being coupled to a concrete form class (mirrors {@link PriceRangeBounds}
 * / {@code DateRange}).
 *
 * <p>{@code providerHasCbu} is server-supplied context (set by the controller from the logged-in user),
 * not user input — the controller disallows binding it. It lets the validator require a CBU when the
 * product offers bank transfer, while the rule itself stays declarative in the validator.
 */
public interface ProductPaymentSelection {

    boolean isAcceptsCash();

    boolean isAcceptsBankTransfer();

    boolean isProviderHasCbu();
}
