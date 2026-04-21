package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class UpdateSurnameForm {

    @NotBlank
    @Size(max = 80)
    private String surname;

    public String getSurname() { return surname; }
    public void setSurname(String surname) { this.surname = surname; }
}
