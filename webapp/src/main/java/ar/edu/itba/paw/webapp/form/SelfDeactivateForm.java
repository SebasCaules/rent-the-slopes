package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.Size;

/** Form for the self-service account soft delete (PAW20-219). The reason is optional. */
public class SelfDeactivateForm {

    @Size(max = 500)
    private String reason;

    public String getReason() { return reason; }
    public void setReason(final String reason) { this.reason = reason; }
}
