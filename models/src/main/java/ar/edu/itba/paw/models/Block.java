package ar.edu.itba.paw.models;

import java.time.LocalDate;
import java.util.Objects;

public class Block {

    private final Long id;
    private final LocalDate blockFrom;
    private final LocalDate blockTo;
    private final Long productId;

    public Block(Long id, LocalDate blockFrom, LocalDate blockTo, Long productId) {
        this.id = id;
        this.blockFrom = blockFrom;
        this.blockTo = blockTo;
        this.productId = productId;
    }

    public Long getId() { return id; }
    public LocalDate getBlockFrom() { return blockFrom; }
    public LocalDate getBlockTo() { return blockTo; }
    public Long getProductId() { return productId; }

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
