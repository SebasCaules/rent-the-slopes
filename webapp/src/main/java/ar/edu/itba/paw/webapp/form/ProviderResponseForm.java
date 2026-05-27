package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class ProviderResponseForm {

    @NotBlank
    @Size(min = 10, max = 2000)
    private String response;

    public String getResponse() { return response; }
    public void setResponse(final String response) { this.response = response; }
}
