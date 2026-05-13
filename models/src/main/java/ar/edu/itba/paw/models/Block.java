package ar.edu.itba.paw.models;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "blocks")
public class Block {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "block_from", nullable = false)
    private LocalDate blockFrom;

    @Column(name = "block_to", nullable = false)
    private LocalDate blockTo;

    @Column(name = "product_id", nullable = false)
    private Integer productId;

    /* package */ Block() {
        // Just for Hibernate
    }

    public Block(Long id, LocalDate blockFrom, LocalDate blockTo, Long productId) {
        this.id = id == null ? null : Math.toIntExact(id);
        this.blockFrom = blockFrom;
        this.blockTo = blockTo;
        this.productId = productId == null ? null : Math.toIntExact(productId);
    }

    public Long getId() { return id == null ? null : id.longValue(); }
    public LocalDate getBlockFrom() { return blockFrom; }
    public LocalDate getBlockTo() { return blockTo; }
    public Long getProductId() { return productId == null ? null : productId.longValue(); }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Block)) return false;
        final Block other = (Block) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Block{id=" + id + ", productId=" + productId + ", blockFrom=" + blockFrom + ", blockTo=" + blockTo + "}";
    }
}
