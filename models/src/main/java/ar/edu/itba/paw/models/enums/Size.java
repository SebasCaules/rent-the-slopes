package ar.edu.itba.paw.models.enums;

public enum Size {

    // CLOTHING
    XXS("XXS"),
    XS("XS"),
    S("S"),
    M("M"),
    L("L"),
    XL("XL"),
    XXL("XXL"),

    // FOOTWEAR
    EU_36("36"),
    EU_36_5("36.5"),
    EU_37("37"),
    EU_37_5("37.5"),
    EU_38("38"),
    EU_38_5("38.5"),
    EU_39("39"),
    EU_39_5("39.5"),
    EU_40("40"),
    EU_40_5("40.5"),
    EU_41("41"),    
    EU_41_5("41.5"),
    EU_42("42"),
    EU_42_5("42.5"),
    EU_43("43"),
    EU_43_5("43.5"),
    EU_44("44"),
    EU_44_5("44.5"),
    EU_45("45"),
    EU_45_5("45.5"),
    EU_46("46"),
    EU_46_5("46.5"),
    EU_47("47"),
    EU_47_5("47.5"),
    EU_48("48");  

    private final String displayName;

    Size(final String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
