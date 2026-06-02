package ar.edu.itba.paw.models;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;

@Entity
@Table(name = "product_delivery_spots")
public class ProductDeliverySpot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "description", nullable = false, length = 200)
    private String description;

    // Soft delete flag (strategy "insert-always"): removing a location flips this to false;
    // a location that comes back is a brand-new row, never a reactivation. Primitive boolean:
    // null carries no meaning. Defaults to true so new rows are active.
    @Column(name = "active", nullable = false)
    private boolean active = true;

    protected ProductDeliverySpot() {
        // Hibernate
    }

    public ProductDeliverySpot(final Product product, final String description) {
        this.product     = product;
        this.description = description;
    }

    public Long getId()            { return id; }
    public String getDescription() { return description; }
    public boolean isActive()      { return active; }

    // Domain mutation invoked by the persistence layer (ProductDeliverySpotDao) to soft-delete.
    public void deactivate() { this.active = false; }
}
