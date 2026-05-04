package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotNull;

public class RentResponseForm {

    @NotNull
    private Boolean accepted;

    public Boolean getAccepted() { return accepted; }
    public void setAccepted(Boolean accepted) { this.accepted = accepted; }
}
