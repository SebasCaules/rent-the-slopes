package ar.edu.itba.paw.models;

import java.time.LocalDate;
import java.util.UUID;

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
}
