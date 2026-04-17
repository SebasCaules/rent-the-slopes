package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.RentStatus;

public class Rent {

    private final Long id;
    private final Long productId;
    private final Long blockId;
    private final Long renterId;
    private final RentStatus status;
    private final Long paymentImageId;

    public Rent(Long id, Long productId, Long blockId, Long renterId) {
        this(id, productId, blockId, renterId, RentStatus.PENDING, null);
    }

    public Rent(Long id, Long productId, Long blockId, Long renterId, RentStatus status) {
        this(id, productId, blockId, renterId, status, null);
    }

    public Rent(Long id, Long productId, Long blockId, Long renterId, RentStatus status, Long paymentImageId) {
        this.id = id;
        this.productId = productId;
        this.blockId = blockId;
        this.renterId = renterId;
        this.status = status;
        this.paymentImageId = paymentImageId;
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public Long getBlockId() { return blockId; }
    public Long getRenterId() { return renterId; }
    public RentStatus getStatus() { return status; }
    public Long getPaymentImageId() { return paymentImageId; }
}
