package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.webapp.validation.annotations.ReportReasonRequired;

import javax.validation.constraints.Size;

public class ReportProductForm {

    @ReportReasonRequired
    private ReportReason reason;

    @Size(max = 1000)
    private String comments;

    public ReportReason getReason() { return reason; }
    public void setReason(final ReportReason reason) { this.reason = reason; }

    public String getComments() { return comments; }

    // Browsers submit textarea line breaks as CRLF (\r\n), but the HTML maxlength attribute counts a
    // newline as a single char. Normalizing to LF on bind keeps the server-side @Size count aligned with
    // what the user actually typed, so a comment filled to the visible limit isn't rejected for the extra
    // \r bytes the browser added (which otherwise bounced the report with a vague "invalid" toast).
    public void setComments(final String comments) {
        this.comments = comments == null ? null : comments.replace("\r\n", "\n");
    }
}
