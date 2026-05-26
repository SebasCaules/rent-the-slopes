package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.ReportReason;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

public class ReportProductForm {

    @NotNull
    private ReportReason reason;

    @Size(max = 1000)
    private String comments;

    public ReportReason getReason() { return reason; }
    public void setReason(final ReportReason reason) { this.reason = reason; }

    public String getComments() { return comments; }
    public void setComments(final String comments) { this.comments = comments; }
}
