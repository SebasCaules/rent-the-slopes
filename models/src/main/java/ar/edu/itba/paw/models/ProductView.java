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
import java.time.LocalDateTime;
import java.util.Objects;

@Entity
@Table(name = "product_views")
public class ProductView {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "last_viewed_at", nullable = false)
    private LocalDateTime lastViewedAt;

    @Column(name = "view_count", nullable = false)
    private int viewCount;

    /* package */ ProductView() {
        // Para Hibernate
    }

    public ProductView(final Product product, final User user, final LocalDateTime lastViewedAt) {
        this.product = product;
        this.user = user;
        this.lastViewedAt = lastViewedAt;
        this.viewCount = 1;
    }

    public void touch(final LocalDateTime now) {
        this.lastViewedAt = now;
        this.viewCount++;
    }

    public Long getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public Long getProductId() {
        return product != null ? product.getId() : null;
    }

    public User getUser() {
        return user;
    }

    public Long getUserId() {
        return user != null ? user.getId() : null;
    }

    public LocalDateTime getLastViewedAt() {
        return lastViewedAt;
    }

    public int getViewCount() {
        return viewCount;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof ProductView)) return false;
        final ProductView other = (ProductView) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "ProductView{id=" + id + ", productId=" + getProductId() + ", userId=" + getUserId()
                + ", viewCount=" + viewCount + "}";
    }
}
