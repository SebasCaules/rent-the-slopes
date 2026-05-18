package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.Product;

public final class CatalogItem {

    private final Product product;
    private final RentPriceResult rentTotal;

    public CatalogItem(final Product product, final RentPriceResult rentTotal) {
        this.product = product;
        this.rentTotal = rentTotal;
    }

    public Product getProduct()           { return product; }
    public RentPriceResult getRentTotal() { return rentTotal; }
}
