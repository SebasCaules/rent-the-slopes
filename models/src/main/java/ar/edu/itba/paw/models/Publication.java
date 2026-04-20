package ar.edu.itba.paw.models;

import java.util.List;

public class Publication {
    private final Product product;
    private final List<Price> prices;
    private final List<Image> images;

    public Publication(Product product, List<Price> prices, List<Image> images) {
        this.product = product;
        this.prices = prices;
        this.images = images;
    }

    public Product getProduct() {
        return product;
    }
    public List<Price> getPrices() {
        return prices;
    }
    public List<Image> getImages() {
        return images;
    }

    //Depende como insertemos los precios en la lista
    public Price getCurrentPrice() {
        return prices.get(0);
    }
}
