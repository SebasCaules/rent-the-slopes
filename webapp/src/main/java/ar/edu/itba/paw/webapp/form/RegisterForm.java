package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.NewUser;
import ar.edu.itba.paw.webapp.validation.annotations.PasswordsMatch;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@PasswordsMatch
public class RegisterForm {

    @NotBlank
    @Size(max = 80)
    private String name;

    @NotBlank
    @Size(max = 80)
    private String surname;

    @NotBlank
    @Email
    @NewUser
    @Size(max = 255)
    private String email;

    @NotBlank
    @Size(min = 8, max = 100)
    private String password;

    @NotBlank
    @Size(min = 8, max = 100)
    private String confirmPassword;

    private String identityChoice;

    private String returnUrl;

    /** Optional. When present, indicates the registration is the acceptance of an admin invite (#20).
     *  The service validates the token against the stub user identified by the email; if valid,
     *  the user is promoted to ADMIN and the token is consumed. */
    @Size(max = 128)
    private String adminInviteToken;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSurname() { return surname; }
    public void setSurname(String surname) { this.surname = surname; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }
    public String getIdentityChoice() { return identityChoice; }
    public void setIdentityChoice(String identityChoice) { this.identityChoice = identityChoice; }
    public String getReturnUrl() { return returnUrl; }
    public void setReturnUrl(String returnUrl) { this.returnUrl = returnUrl; }
    public String getAdminInviteToken() { return adminInviteToken; }
    public void setAdminInviteToken(String adminInviteToken) { this.adminInviteToken = adminInviteToken; }
}
