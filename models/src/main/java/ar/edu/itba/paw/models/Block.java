package ar.edu.itba.paw.models;

import java.time.LocalDate;
import java.util.UUID;

public class Block {

    private final UUID id;
    private final LocalDate blockFrom;
    private final LocalDate blockTo;
    private final UUID productId;

    public Block(UUID id, LocalDate blockFrom, LocalDate blockTo, UUID productId) {
        this.id = id;
        this.blockFrom = blockFrom;
        this.blockTo = blockTo;
        this.productId = productId;
    }

    public UUID getId() { return id; }
    public LocalDate getBlockFrom() { return blockFrom; }
    public LocalDate getBlockTo() { return blockTo; }
    public UUID getProductId() { return productId; }
}
