package ar.edu.itba.paw.webapp.validation;

/**
 * Contract the profile CBU form implements so {@code CbuRemovableValidator} can block clearing the CBU
 * while the provider still needs it, without coupling to a concrete form class.
 *
 * <p>{@code bankTransferObligation} is server-supplied context (set by the controller from the provider's
 * products + unsettled rents), not user input — the controller disallows binding it. {@code true} means
 * the provider has at least one product offering bank transfer or an unsettled bank-transfer rent, so the
 * CBU may not be removed.
 */
public interface CbuClearable {

    String getCbu();

    boolean isBankTransferObligation();
}
