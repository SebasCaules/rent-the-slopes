package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.webapp.validation.annotations.AdminSelectableResolution;

import javax.validation.constraints.AssertTrue;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

public class BulkResolveReportsForm {

    @NotNull
    @AdminSelectableResolution
    private ReportResolution resolution;

    @Size(max = 500)
    private String reason;

    @AssertTrue(message = "{validation.bulkResolve.confirmation}")
    private boolean confirmed;

    public ReportResolution getResolution() { return resolution; }
    public void setResolution(final ReportResolution resolution) { this.resolution = resolution; }

    public String getReason() { return reason; }

    // Browsers submit textarea line breaks as CRLF (\r\n), but the HTML maxlength attribute counts a
    // newline as a single char. Normalizing to LF on bind keeps the server-side @Size count aligned with
    // what the user actually typed, so a reason filled to the visible limit isn't rejected for the extra
    // \r bytes the browser added.
    public void setReason(final String reason) {
        this.reason = reason == null ? null : reason.replace("\r\n", "\n");
    }

    public boolean isConfirmed() { return confirmed; }
    public void setConfirmed(final boolean confirmed) { this.confirmed = confirmed; }
}
