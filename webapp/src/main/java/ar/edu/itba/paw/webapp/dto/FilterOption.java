package ar.edu.itba.paw.webapp.dto;

public class FilterOption {
    private final String value;
    private final String labelCode;
    private final boolean selected;

    public FilterOption(final String value, final String labelCode, final boolean selected) {
        this.value = value;
        this.labelCode = labelCode;
        this.selected = selected;
    }

    public String getValue() { return value; }
    public String getLabelCode() { return labelCode; }
    public boolean isSelected() { return selected; }
}
