package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotNull;

public class RentResponseForm {

    @NotNull
    private Long rentId;

    @NotNull
    private Boolean accepted;

    public Long getRentId() { return rentId; }
    public void setRentId(Long rentId) { this.rentId = rentId; }
    public Boolean getAccepted() { return accepted; }
    public void setAccepted(Boolean accepted) { this.accepted = accepted; }
}