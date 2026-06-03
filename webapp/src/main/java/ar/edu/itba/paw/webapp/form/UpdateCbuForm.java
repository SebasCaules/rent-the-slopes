package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

public class UpdateCbuForm {

    // Empty string ("") is a valid submission — it means "clear the CBU".
    // The publication-time invariant (CBU required to publish) is enforced separately
    // by UserService.getMissingPublishPrerequisites, not by this form constraint.
    @Size(max = 22)
    @Pattern(regexp = "^$|^\\d{22}$", message = "{cbu.invalid}")
    private String cbu;

    public String getCbu() { return cbu; }
    public void setCbu(String cbu) { this.cbu = cbu; }
}
