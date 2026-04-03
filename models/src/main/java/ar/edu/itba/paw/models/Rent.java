package ar.edu.itba.paw.models;

public class Rent {

    private final Long id;
    private final Long productId;
    private final Long blockId;
    private final Long renterId;

    public Rent(Long id, Long productId, Long blockId, Long renterId) {
        this.id = id;
        this.productId = productId;
        this.blockId = blockId;
        this.renterId = renterId;
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public Long getBlockId() { return blockId; }
    public Long getRenterId() { return renterId; }
}
