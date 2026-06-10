package ar.edu.itba.paw.models.enums;

public enum Size implements HasSlug, HasMessageCode {

    // CLOTHING
    XXS("xxs", CategoryGroup.CLOTHING),
    XS("xs", CategoryGroup.CLOTHING),
    S("s", CategoryGroup.CLOTHING),
    M("m", CategoryGroup.CLOTHING),
    L("l", CategoryGroup.CLOTHING),
    XL("xl", CategoryGroup.CLOTHING),
    XXL("xxl", CategoryGroup.CLOTHING),

    // FOOTWEAR
    EU_36("eu-36", CategoryGroup.FOOTWEAR),
    EU_36_5("eu-36-5", CategoryGroup.FOOTWEAR),
    EU_37("eu-37", CategoryGroup.FOOTWEAR),
    EU_37_5("eu-37-5", CategoryGroup.FOOTWEAR),
    EU_38("eu-38", CategoryGroup.FOOTWEAR),
    EU_38_5("eu-38-5", CategoryGroup.FOOTWEAR),
    EU_39("eu-39", CategoryGroup.FOOTWEAR),
    EU_39_5("eu-39-5", CategoryGroup.FOOTWEAR),
    EU_40("eu-40", CategoryGroup.FOOTWEAR),
    EU_40_5("eu-40-5", CategoryGroup.FOOTWEAR),
    EU_41("eu-41", CategoryGroup.FOOTWEAR),
    EU_41_5("eu-41-5", CategoryGroup.FOOTWEAR),
    EU_42("eu-42", CategoryGroup.FOOTWEAR),
    EU_42_5("eu-42-5", CategoryGroup.FOOTWEAR),
    EU_43("eu-43", CategoryGroup.FOOTWEAR),
    EU_43_5("eu-43-5", CategoryGroup.FOOTWEAR),
    EU_44("eu-44", CategoryGroup.FOOTWEAR),
    EU_44_5("eu-44-5", CategoryGroup.FOOTWEAR),
    EU_45("eu-45", CategoryGroup.FOOTWEAR),
    EU_45_5("eu-45-5", CategoryGroup.FOOTWEAR),
    EU_46("eu-46", CategoryGroup.FOOTWEAR),
    EU_46_5("eu-46-5", CategoryGroup.FOOTWEAR),
    EU_47("eu-47", CategoryGroup.FOOTWEAR),
    EU_47_5("eu-47-5", CategoryGroup.FOOTWEAR),
    EU_48("eu-48", CategoryGroup.FOOTWEAR);

    private final String slug;
    private final CategoryGroup group;

    Size(final String slug, final CategoryGroup group) {
        this.slug = slug;
        this.group = group;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    @Override
    public String getMessageCode() {
        return "enum.size." + slug;
    }

    public static Size fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "size");
    }

    public static java.util.Optional<Size> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }

    public CategoryGroup getCategoryGroup() {
        return group;
    }

    public boolean isValidForCategory(final Category category) {
        return category.getCategoryGroup() == this.group;
    }
}
