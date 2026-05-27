package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.ReportResolution;

import javax.validation.constraints.AssertTrue;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

public class BulkResolveReportsForm {

    @NotNull
    private ReportResolution resolution;

    @Size(max = 500)
    private String reason;

    @AssertTrue(message = "{validation.bulkResolve.confirmation}")
    private boolean confirmed;

    public ReportResolution getResolution() { return resolution; }
    public void setResolution(final ReportResolution resolution) { this.resolution = resolution; }

    public String getReason() { return reason; }
    public void setReason(final String reason) { this.reason = reason; }

    public boolean isConfirmed() { return confirmed; }
    public void setConfirmed(final boolean confirmed) { this.confirmed = confirmed; }
}
