package ar.edu.itba.paw.models;

import java.util.UUID;

public class Rent {

    private final UUID id;
    private final UUID productId;
    private final UUID blockId;
    private final long renterId;

    public Rent(UUID id, UUID productId, UUID blockId, long renterId) {
        this.id = id;
        this.productId = productId;
        this.blockId = blockId;
        this.renterId = renterId;
    }

    public UUID getId() { return id; }
    public UUID getProductId() { return productId; }
    public UUID getBlockId() { return blockId; }
    public long getRenterId() { return renterId; }
}
