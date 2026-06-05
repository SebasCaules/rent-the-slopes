package ar.edu.itba.paw.models;

import java.io.Serializable;
import java.util.Objects;

/**
 * Composite-key class for {@link ProductPickupSpot} (the product↔pickup-spot bridge).
 * JPA derived-identity rule: the field names match the entity's {@code @Id} associations
 * ({@code product}, {@code pickupSpot}) and their types are the id types of those entities ({@code Long}).
 */
public class ProductPickupSpotId implements Serializable {

    private Long product;
    private Long pickupSpot;

    public ProductPickupSpotId() {
        // JPA
    }

    public ProductPickupSpotId(final Long product, final Long pickupSpot) {
        this.product = product;
        this.pickupSpot = pickupSpot;
    }

    public Long getProduct()    { return product; }
    public Long getPickupSpot() { return pickupSpot; }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof ProductPickupSpotId)) return false;
        final ProductPickupSpotId other = (ProductPickupSpotId) o;
        return Objects.equals(product, other.product) && Objects.equals(pickupSpot, other.pickupSpot);
    }

    @Override
    public int hashCode() {
        return Objects.hash(product, pickupSpot);
    }
}
