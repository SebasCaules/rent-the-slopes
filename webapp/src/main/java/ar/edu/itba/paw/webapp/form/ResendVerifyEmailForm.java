package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.Size;

public class ResendVerifyEmailForm {

    @Size(max = 255)
    private String email;

    public String getEmail() { return email; }
    public void setEmail(final String email) { this.email = email; }
}
