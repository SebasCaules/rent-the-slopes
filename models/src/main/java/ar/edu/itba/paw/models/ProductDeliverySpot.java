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

    protected ProductDeliverySpot() {
        // Hibernate
    }

    public ProductDeliverySpot(final Product product, final String description) {
        this.product     = product;
        this.description = description;
    }

    public Long getId()            { return id; }
    public String getDescription() { return description; }
}
