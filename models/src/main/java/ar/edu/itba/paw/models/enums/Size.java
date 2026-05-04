package ar.edu.itba.paw.models.enums;

public enum Size implements HasDisplayName, HasSlug {

    // CLOTHING
    XXS("xxs", "XXS", CategoryGroup.CLOTHING),
    XS("xs", "XS", CategoryGroup.CLOTHING),
    S("s", "S", CategoryGroup.CLOTHING),
    M("m", "M", CategoryGroup.CLOTHING),
    L("l", "L", CategoryGroup.CLOTHING),
    XL("xl", "XL", CategoryGroup.CLOTHING),
    XXL("xxl", "XXL", CategoryGroup.CLOTHING),

    // FOOTWEAR
    EU_36("eu-36", "36", CategoryGroup.FOOTWEAR),
    EU_36_5("eu-36-5", "36.5", CategoryGroup.FOOTWEAR),
    EU_37("eu-37", "37", CategoryGroup.FOOTWEAR),
    EU_37_5("eu-37-5", "37.5", CategoryGroup.FOOTWEAR),
    EU_38("eu-38", "38", CategoryGroup.FOOTWEAR),
    EU_38_5("eu-38-5", "38.5", CategoryGroup.FOOTWEAR),
    EU_39("eu-39", "39", CategoryGroup.FOOTWEAR),
    EU_39_5("eu-39-5", "39.5", CategoryGroup.FOOTWEAR),
    EU_40("eu-40", "40", CategoryGroup.FOOTWEAR),
    EU_40_5("eu-40-5", "40.5", CategoryGroup.FOOTWEAR),
    EU_41("eu-41", "41", CategoryGroup.FOOTWEAR),
    EU_41_5("eu-41-5", "41.5", CategoryGroup.FOOTWEAR),
    EU_42("eu-42", "42", CategoryGroup.FOOTWEAR),
    EU_42_5("eu-42-5", "42.5", CategoryGroup.FOOTWEAR),
    EU_43("eu-43", "43", CategoryGroup.FOOTWEAR),
    EU_43_5("eu-43-5", "43.5", CategoryGroup.FOOTWEAR),
    EU_44("eu-44", "44", CategoryGroup.FOOTWEAR),
    EU_44_5("eu-44-5", "44.5", CategoryGroup.FOOTWEAR),
    EU_45("eu-45", "45", CategoryGroup.FOOTWEAR),
    EU_45_5("eu-45-5", "45.5", CategoryGroup.FOOTWEAR),
    EU_46("eu-46", "46", CategoryGroup.FOOTWEAR),
    EU_46_5("eu-46-5", "46.5", CategoryGroup.FOOTWEAR),
    EU_47("eu-47", "47", CategoryGroup.FOOTWEAR),
    EU_47_5("eu-47-5", "47.5", CategoryGroup.FOOTWEAR),
    EU_48("eu-48", "48", CategoryGroup.FOOTWEAR);

    private final String slug;
    private final String displayName;
    private final CategoryGroup group;

    Size(final String slug, final String displayName, final CategoryGroup group) {
        this.slug = slug;
        this.displayName = displayName;
        this.group = group;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static Size fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "size");
    }

    public static java.util.Optional<Size> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }

    @Override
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
