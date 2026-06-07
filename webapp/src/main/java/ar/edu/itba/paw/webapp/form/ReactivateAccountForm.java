package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.ReactivatableAccount;
import ar.edu.itba.paw.webapp.validation.interfaces.EmailAndPasswordHolder;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

/**
 * Form for the self-reactivation endpoint (PAW20-219). The user proves identity with their
 * existing email + password — no extra token. The {@link ReactivatableAccount} class-level
 * constraint renders inline credential / not-self errors; {@code UserService.selfReactivate}
 * re-checks the same rules defensively.
 */
@ReactivatableAccount
public class ReactivateAccountForm implements EmailAndPasswordHolder {

    @NotBlank
    @Email
    @Size(max = 254)
    private String email;

    @NotBlank
    @Size(max = 200)
    private String password;

    public void setEmail(final String email) { this.email = email; }
    public void setPassword(final String password) { this.password = password; }
    
    @Override
    public String getEmail() { return email; }
    
    @Override
    public String getPassword() { return password; }
}
