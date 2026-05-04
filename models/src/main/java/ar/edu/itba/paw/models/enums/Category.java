package ar.edu.itba.paw.models.enums;

public enum Category implements HasDisplayName, HasSlug {
    JACKET("jacket", "Campera", CategoryGroup.CLOTHING),
    PANTS("pants", "Pantalón", CategoryGroup.CLOTHING),
    BASE_LAYER("base-layer", "Primera Capa", CategoryGroup.CLOTHING),
    MID_LAYER("mid-layer", "Capa Intermedia", CategoryGroup.CLOTHING),
    SNOWSUIT("snowsuit", "Traje de Nieve", CategoryGroup.CLOTHING),
    VEST("vest", "Chaleco", CategoryGroup.CLOTHING),

    SKIS("skis", "Esquís", CategoryGroup.EQUIPMENT),
    SKI_POLES("ski-poles", "Bastones de Esquí", CategoryGroup.EQUIPMENT),
    SNOWBOARD("snowboard", "Snowboard", CategoryGroup.EQUIPMENT),

    SKI_BOOTS("ski-boots", "Botas de Esquí", CategoryGroup.FOOTWEAR),
    SNOWBOARD_BOOTS("snowboard-boots", "Botas de Snowboard", CategoryGroup.FOOTWEAR),

    GLOVES("gloves", "Guantes", CategoryGroup.ACCESSORIES),
    HELMET("helmet", "Casco", CategoryGroup.ACCESSORIES),
    GOGGLES("goggles", "Antiparras", CategoryGroup.ACCESSORIES);

    private final String slug;
    private final String displayName;
    private final CategoryGroup group;

    Category(final String slug, final String displayName, final CategoryGroup group) {
        this.slug = slug;
        this.displayName = displayName;
        this.group = group;
    }

    @Override
    public String getSlug() {
        return slug;
    }

    public static Category fromSlug(final String slug) {
        return HasSlug.fromSlug(slug, values(), "category");
    }

    public static java.util.Optional<Category> tryFromSlug(final String slug) {
        return HasSlug.tryFromSlug(slug, values());
    }

    @Override
    public String getDisplayName() {
         return displayName;
    }

    public CategoryGroup getCategoryGroup() {
        return group;
    }

    public boolean usesSize() {
        return group == CategoryGroup.CLOTHING || group == CategoryGroup.FOOTWEAR;
    }
}
