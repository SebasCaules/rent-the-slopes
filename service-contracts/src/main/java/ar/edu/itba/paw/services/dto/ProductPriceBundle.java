package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.Price;

import java.util.Collections;
import java.util.List;

public final class ProductPriceBundle {

    private final Price effective;
    private final Price defaultPrice;
    private final List<Price> effectiveSpecials;

    public ProductPriceBundle(final Price effective, final Price defaultPrice, final List<Price> effectiveSpecials) {
        this.effective = effective;
        this.defaultPrice = defaultPrice;
        this.effectiveSpecials = effectiveSpecials != null ? effectiveSpecials : Collections.emptyList();
    }

    public Price getEffective() { return effective; }
    public Price getDefaultPrice() { return defaultPrice; }
    public List<Price> getEffectiveSpecials() { return effectiveSpecials; }
}
