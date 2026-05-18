package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.Size;

public class DeactivateUserForm {

    @Size(max = 500)
    private String reason;

    public String getReason() { return reason; }
    public void setReason(final String reason) { this.reason = reason; }
}
