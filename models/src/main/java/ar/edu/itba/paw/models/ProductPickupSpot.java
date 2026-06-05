package ar.edu.itba.paw.models;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.Id;
import javax.persistence.IdClass;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

/**
 * Bridge entity: which pickup spots of a user's catalog a given product offers.
 * Maps {@code delivery_spots_per_product}. Composite PK {@code (product_id, delivery_spot_id)} via
 * {@link ProductPickupSpotId} (derived identity from the two {@code @ManyToOne @Id} associations).
 * Soft delete via {@code active}: one row per (product, spot) pair, toggled — never deleted.
 */
@Entity
@Table(name = "delivery_spots_per_product")
@IdClass(ProductPickupSpotId.class)
public class ProductPickupSpot {

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_spot_id", nullable = false)
    private PickupSpot pickupSpot;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected ProductPickupSpot() {
        // Hibernate
    }

    public ProductPickupSpot(final Product product, final PickupSpot pickupSpot) {
        this.product = product;
        this.pickupSpot = pickupSpot;
    }

    public Product getProduct()       { return product; }
    public PickupSpot getPickupSpot() { return pickupSpot; }
    public boolean isActive()         { return active; }

    // Domain mutations invoked by the persistence layer over a managed entity.
    public void deactivate() { this.active = false; }
    public void reactivate() { this.active = true; }
}
