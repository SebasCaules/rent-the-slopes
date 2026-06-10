package ar.edu.itba.paw.models.enums;

public enum Category implements HasSlug, HasMessageCode {
    JACKET("jacket", CategoryGroup.CLOTHING),
    PANTS("pants", CategoryGroup.CLOTHING),
    BASE_LAYER("base-layer", CategoryGroup.CLOTHING),
    MID_LAYER("mid-layer", CategoryGroup.CLOTHING),
    SNOWSUIT("snowsuit", CategoryGroup.CLOTHING),
    VEST("vest", CategoryGroup.CLOTHING),

    SKIS("skis", CategoryGroup.EQUIPMENT),
    SKI_POLES("ski-poles", CategoryGroup.EQUIPMENT),
    SNOWBOARD("snowboard", CategoryGroup.EQUIPMENT),

    SKI_BOOTS("ski-boots", CategoryGroup.FOOTWEAR),
    SNOWBOARD_BOOTS("snowboard-boots", CategoryGroup.FOOTWEAR),

    GLOVES("gloves", CategoryGroup.ACCESSORIES),
    HELMET("helmet", CategoryGroup.ACCESSORIES),
    GOGGLES("goggles", CategoryGroup.ACCESSORIES);

    private final String slug;
    private final CategoryGroup group;

    Category(final String slug, final CategoryGroup group) {
        this.slug = slug;
        this.group = group;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    @Override
    public String getMessageCode() {
        return "enum.category." + slug;
    }

    public static Category fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "category");
    }

    public static java.util.Optional<Category> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }

    public CategoryGroup getCategoryGroup() {
        return group;
    }

    public boolean usesSize() {
        return group == CategoryGroup.CLOTHING || group == CategoryGroup.FOOTWEAR;
    }
}
