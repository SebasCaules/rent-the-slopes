package ar.edu.itba.paw.models.enums;

public enum Category implements HasDisplayName {
    JACKET("Campera", CategoryGroup.CLOTHING),
    PANTS("Pantalón", CategoryGroup.CLOTHING),
    BASE_LAYER("Primera Capa", CategoryGroup.CLOTHING),
    MID_LAYER("Capa Intermedia", CategoryGroup.CLOTHING),
    SNOWSUIT("Traje de Nieve", CategoryGroup.CLOTHING),
    VEST("Chaleco", CategoryGroup.CLOTHING),

    SKIS("Esquís", CategoryGroup.EQUIPMENT),
    SKI_POLES("Bastones de Esquí", CategoryGroup.EQUIPMENT),
    SNOWBOARD("Snowboard", CategoryGroup.EQUIPMENT),

    SKI_BOOTS("Botas de Esquí", CategoryGroup.FOOTWEAR),
    SNOWBOARD_BOOTS("Botas de Snowboard", CategoryGroup.FOOTWEAR),

    GLOVES("Guantes", CategoryGroup.ACCESSORIES),
    HELMET("Casco", CategoryGroup.ACCESSORIES),
    GOGGLES("Antiparras", CategoryGroup.ACCESSORIES);

    private final String displayName;
    private final CategoryGroup group;

    Category(final String displayName, final CategoryGroup group) {
        this.displayName = displayName;
        this.group = group;
    }

    public String getDisplayName() {
         return displayName;
    }

    public CategoryGroup getCategoryGroup() {
        return group;
    }
}
