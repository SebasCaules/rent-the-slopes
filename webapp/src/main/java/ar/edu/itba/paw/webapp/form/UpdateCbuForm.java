package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.CbuClearable;
import ar.edu.itba.paw.webapp.validation.annotations.CbuRemovable;

import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@CbuRemovable
public class UpdateCbuForm implements CbuClearable {

    // Empty string ("") is a valid format — it means "clear the CBU". Clearing is only allowed when the
    // provider has no bank-transfer obligation; that rule is enforced by @CbuRemovable (which reads
    // bankTransferObligation, supplied by the controller).
    @Size(max = 22)
    @Pattern(regexp = "^$|^\\d{22}$", message = "{cbu.invalid}")
    private String cbu;

    // Server-supplied context (not bindable): true when the provider has a product offering bank transfer
    // or an unsettled bank-transfer rent, so the CBU may not be removed.
    private boolean bankTransferObligation;

    @Override
    public String getCbu() { return cbu; }
    public void setCbu(final String cbu) { this.cbu = cbu; }

    @Override
    public boolean isBankTransferObligation() { return bankTransferObligation; }
    public void setBankTransferObligation(final boolean bankTransferObligation) { this.bankTransferObligation = bankTransferObligation; }
}
