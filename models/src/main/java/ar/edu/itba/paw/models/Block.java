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
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "blocks")
public class Block {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "block_from", nullable = false)
    private LocalDate blockFrom;

    @Column(name = "block_to", nullable = false)
    private LocalDate blockTo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    /* package */ Block() {
        // Just for Hibernate
    }

    public Block(Long id, LocalDate blockFrom, LocalDate blockTo, Product product) {
        this.id = id;
        this.blockFrom = blockFrom;
        this.blockTo = blockTo;
        this.product = product;
    }

    public Long getId() { return id; }
    public LocalDate getBlockFrom() { return blockFrom; }
    public LocalDate getBlockTo() { return blockTo; }
    public Product getProduct() { return product; }

    public String getBlockFromDisplay() { return DisplayFormat.fmtDate(blockFrom); }
    public String getBlockToDisplay()   { return DisplayFormat.fmtDate(blockTo); }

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
        return "Block{id=" + id + ", productId=" + (product != null ? product.getId() : null) + ", blockFrom=" + blockFrom + ", blockTo=" + blockTo + "}";
    }
}
