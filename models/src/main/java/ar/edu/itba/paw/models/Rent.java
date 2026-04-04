package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.RentStatus;

public class Rent {

    private final Long id;
    private final Long productId;
    private final Long blockId;
    private final Long renterId;
    private final RentStatus status;

    public Rent(Long id, Long productId, Long blockId, Long renterId) {
        this(id, productId, blockId, renterId, RentStatus.PENDING);
    }

    public Rent(Long id, Long productId, Long blockId, Long renterId, RentStatus status) {
        this.id = id;
        this.productId = productId;
        this.blockId = blockId;
        this.renterId = renterId;
        this.status = status;
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public Long getBlockId() { return blockId; }
    public Long getRenterId() { return renterId; }
    public RentStatus getStatus() { return status; }
}
