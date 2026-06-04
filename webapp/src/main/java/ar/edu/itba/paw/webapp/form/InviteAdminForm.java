package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.util.Locale;

public class InviteAdminForm {

    @NotBlank
    @Email
    @Size(max = 255)
    private String email;

    public String getEmail() { return email; }

    public void setEmail(final String email) {
        // Persist with the same normalization the service applies (UserServiceImpl.inviteAdmin does
        // trim + toLowerCase). Keeps the flash UI ("we invited X") consistent with the stored row.
        this.email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
