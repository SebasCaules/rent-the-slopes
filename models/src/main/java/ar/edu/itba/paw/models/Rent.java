package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.util.Objects;

public class Rent {

    private final Long id;
    private final Long productId;
    private final Product product;
    private final Long blockId;
    private final Block block;
    private final Long renterId;
    private final RentStatus status;
    private final Long paymentImageId;
    private final Long priceId;
    private final boolean reminderSent;
    private final BigDecimal totalPrice;
    private final Currency currency;

    public Rent(final Long id, final Long productId, final Long blockId, final Long renterId) {
        this(id, productId, null, blockId, null, renterId, RentStatus.PENDING, null, null, false, null, null);
    }

    public Rent(final Long id, final Long productId, final Long blockId, final Long renterId,
                final RentStatus status) {
        this(id, productId, null, blockId, null, renterId, status, null, null, false, null, null);
    }

    public Rent(final Long id, final Long productId, final Long blockId, final Long renterId,
                final RentStatus status, final Long paymentImageId) {
        this(id, productId, null, blockId, null, renterId, status, paymentImageId, null, false, null, null);
    }

    public Rent(final Long id, final Long productId, final Product product, final Long blockId,
                final Long renterId, final RentStatus status, final Long paymentImageId) {
        this(id, productId, product, blockId, null, renterId, status, paymentImageId, null, false, null, null);
    }

    public Rent(final Long id, final Long productId, final Product product, final Long blockId,
                final Block block, final Long renterId, final RentStatus status, final Long paymentImageId,
                final Long priceId, final boolean reminderSent,
                final BigDecimal totalPrice, final Currency currency) {
        this.id = id;
        this.productId = productId;
        this.product = product;
        this.blockId = blockId;
        this.block = block;
        this.renterId = renterId;
        this.status = status;
        this.paymentImageId = paymentImageId;
        this.priceId = priceId;
        this.reminderSent = reminderSent;
        this.totalPrice = totalPrice;
        this.currency = currency;
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public Product getProduct() { return product; }
    public Long getBlockId() { return blockId; }
    public Block getBlock() { return block; }
    public Long getRenterId() { return renterId; }
    public RentStatus getStatus() { return status; }
    public Long getPaymentImageId() { return paymentImageId; }
    public Long getPriceId() { return priceId; }
    public boolean isReminderSent() { return reminderSent; }
    public BigDecimal getTotalPrice() { return totalPrice; }
    public Currency getCurrency() { return currency; }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Rent)) return false;
        final Rent other = (Rent) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Rent{id=" + id + ", productId=" + productId + ", renterId=" + renterId + ", status=" + status + "}";
    }
}
