package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.Size;

public class UpdateAddressForm {

    @Size(max = 200)
    private String address;

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
}
