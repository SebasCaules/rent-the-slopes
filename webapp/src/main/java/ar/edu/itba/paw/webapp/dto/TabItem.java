package ar.edu.itba.paw.webapp.dto;

public class TabItem {
    private final String slug;
    private final String labelCode;
    private final Long count;
    private final String href;
    private final boolean active;
    private final boolean urgent;

    public TabItem(final String slug, final String labelCode, final Long count, final String href,
                   final boolean active, final boolean urgent) {
        this.slug = slug;
        this.labelCode = labelCode;
        this.count = count;
        this.href = href;
        this.active = active;
        this.urgent = urgent;
    }

    public String getSlug() { return slug; }
    public String getLabelCode() { return labelCode; }
    public Long getCount() { return count; }
    public String getHref() { return href; }
    public boolean isActive() { return active; }
    public boolean isUrgent() { return urgent; }
}
