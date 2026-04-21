package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.PasswordsMatch;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@PasswordsMatch
public class ResetPasswordForm {

    @NotBlank
    @Size(min = 8, max = 100)
    private String password;

    @NotBlank
    @Size(min = 8, max = 100)
    private String confirmPassword;

    @NotBlank
    private String token;

    public String getPassword() { return password; }
    public void setPassword(final String password) { this.password = password; }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(final String confirmPassword) { this.confirmPassword = confirmPassword; }

    public String getToken() { return token; }
    public void setToken(final String token) { this.token = token; }
}
