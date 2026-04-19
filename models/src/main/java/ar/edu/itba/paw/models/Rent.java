package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.RentStatus;

public class Rent {

    private final Long id;
    private final Long productId;
    private final Product product; //conservo productId para ir haciendo la migración del join más adelante sin romper nada
    private final Long blockId;
    private final Block block;
    private final Long renterId;
    private final RentStatus status;
    private final Long paymentImageId;

    public Rent(final Long id, final Long productId, final Long blockId, final Long renterId) {
        this(id, productId, null, blockId, renterId, RentStatus.PENDING, null);
    }

    public Rent(final Long id, final Long productId, final Long blockId, final Long renterId, final RentStatus status) {
        this(id, productId, null, blockId, renterId, status, null);
    }

    public Rent(final Long id, final Long productId, final Long blockId, final Long renterId, final RentStatus status, final Long paymentImageId) {
        this(id, productId, null, blockId, renterId, status, paymentImageId);
    }

    public Rent(final Long id, final Long productId, final Product product, final Long blockId,
                final Long renterId, final RentStatus status, final Long paymentImageId) {
        this(id, productId, product, blockId, null, renterId, status, paymentImageId);
    }

    public Rent(final Long id, final Long productId, final Product product, final Long blockId,
                final Block block, final Long renterId, final RentStatus status, final Long paymentImageId) {
        this.id = id;
        this.productId = productId;
        this.product = product;
        this.blockId = blockId;
        this.block = block;
        this.renterId = renterId;
        this.status = status;
        this.paymentImageId = paymentImageId;
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public Product getProduct() { return product; }
    public Long getBlockId() { return blockId; }
    public Block getBlock() { return block; }
    public Long getRenterId() { return renterId; }
    public RentStatus getStatus() { return status; }
    public Long getPaymentImageId() { return paymentImageId; }
}
