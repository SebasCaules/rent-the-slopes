package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class UpdateNameForm {

    @NotBlank
    @Size(max = 80)
    private String name;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
