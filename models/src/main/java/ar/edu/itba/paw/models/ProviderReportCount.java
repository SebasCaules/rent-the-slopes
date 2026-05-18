package ar.edu.itba.paw.models;

/** Read DTO for the "providers with multiple reports" view. */
public final class ProviderReportCount {
    private final Long providerId;
    private final String providerEmail;
    private final long reportCount;

    public ProviderReportCount(final Long providerId, final String providerEmail, final long reportCount) {
        this.providerId = providerId;
        this.providerEmail = providerEmail;
        this.reportCount = reportCount;
    }

    public Long getProviderId()      { return providerId; }
    public String getProviderEmail() { return providerEmail; }
    public long getReportCount()     { return reportCount; }
}
