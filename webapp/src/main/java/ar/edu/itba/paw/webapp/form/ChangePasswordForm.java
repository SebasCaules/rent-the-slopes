package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.NewPasswordMatch;
import ar.edu.itba.paw.webapp.validation.interfaces.NewPasswordsMatching;
import ar.edu.itba.paw.webapp.validation.annotations.CurrentPasswordMatches;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@NewPasswordMatch
public class ChangePasswordForm implements NewPasswordsMatching {

    @NotBlank
    @CurrentPasswordMatches
    private String currentPassword;

    @NotBlank
    @Size(min = 8, max = 100)
    private String newPassword;

    @NotBlank
    @Size(min = 8, max = 100)
    private String confirmPassword;

    public String getCurrentPassword() { return currentPassword; }
    public void setCurrentPassword(String currentPassword) { this.currentPassword = currentPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }
    
    @Override
    public String getNewPassword() { return newPassword; }
    
    @Override
    public String getConfirmPassword() { return confirmPassword; }
}
