package ar.edu.itba.paw.models.enums;

public enum Size implements HasDisplayName {

    // CLOTHING
    XXS("XXS", CategoryGroup.CLOTHING),
    XS("XS", CategoryGroup.CLOTHING),
    S("S", CategoryGroup.CLOTHING),
    M("M", CategoryGroup.CLOTHING),
    L("L", CategoryGroup.CLOTHING),
    XL("XL", CategoryGroup.CLOTHING),
    XXL("XXL", CategoryGroup.CLOTHING),

    // FOOTWEAR
    EU_36("36", CategoryGroup.FOOTWEAR),
    EU_36_5("36.5", CategoryGroup.FOOTWEAR),
    EU_37("37", CategoryGroup.FOOTWEAR),
    EU_37_5("37.5", CategoryGroup.FOOTWEAR),
    EU_38("38", CategoryGroup.FOOTWEAR),
    EU_38_5("38.5", CategoryGroup.FOOTWEAR),
    EU_39("39", CategoryGroup.FOOTWEAR),
    EU_39_5("39.5", CategoryGroup.FOOTWEAR),
    EU_40("40", CategoryGroup.FOOTWEAR),
    EU_40_5("40.5", CategoryGroup.FOOTWEAR),
    EU_41("41", CategoryGroup.FOOTWEAR),    
    EU_41_5("41.5", CategoryGroup.FOOTWEAR),
    EU_42("42", CategoryGroup.FOOTWEAR),
    EU_42_5("42.5", CategoryGroup.FOOTWEAR),
    EU_43("43", CategoryGroup.FOOTWEAR),
    EU_43_5("43.5", CategoryGroup.FOOTWEAR),
    EU_44("44", CategoryGroup.FOOTWEAR),
    EU_44_5("44.5", CategoryGroup.FOOTWEAR),
    EU_45("45", CategoryGroup.FOOTWEAR),
    EU_45_5("45.5", CategoryGroup.FOOTWEAR),
    EU_46("46", CategoryGroup.FOOTWEAR),
    EU_46_5("46.5", CategoryGroup.FOOTWEAR),
    EU_47("47", CategoryGroup.FOOTWEAR),
    EU_47_5("47.5", CategoryGroup.FOOTWEAR),
    EU_48("48", CategoryGroup.FOOTWEAR);  

    private final String displayName;
    private final CategoryGroup group;

    Size(final String displayName, final CategoryGroup group) {
        this.displayName = displayName;
        this.group = group;
    }

    public String getDisplayName() {
        return displayName;
    }

    public CategoryGroup getCategoryGroup() {
        return group;
    }

    public boolean isValidForCategory(Category category) {
        return category.getCategoryGroup() == this.group;
    }
}
