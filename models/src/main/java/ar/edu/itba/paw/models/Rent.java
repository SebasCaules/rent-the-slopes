package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentStatus;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;

@Entity
@Table(name = "rents")
public class Rent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "block_id")
    private Block block;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "renter_id")
    private User renter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private RentStatus status;

    @Column(name = "payment_image_id")
    private Long paymentImageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "price_id")
    private Price price;

    @Column(name = "reminder_sent", nullable = false)
    private boolean reminderSent;

    @Column(name = "total_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private Currency currency;

    protected Rent() {}

    public Rent(final Product product, final Block block, final User renter,
                final BigDecimal totalPrice, final Currency currency) {
        this.product = product;
        this.block = block;
        this.renter = renter;
        this.status = RentStatus.PENDING;
        this.reminderSent = false;
        this.totalPrice = totalPrice;
        this.currency = currency;
    }

    /** Test-only constructor — sets id and key relational fields without Hibernate lifecycle. */
    public Rent(final Long id, final Product product, final Block block, final User renter,
                final RentStatus status, final Long paymentImageId) {
        this.id = id;
        this.product = product;
        this.block = block;
        this.renter = renter;
        this.status = status;
        this.paymentImageId = paymentImageId;
    }

    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public Block getBlock() { return block; }
    public User getRenter() { return renter; }
    public RentStatus getStatus() { return status; }
    public Long getPaymentImageId() { return paymentImageId; }
    public Price getPrice() { return price; }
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
        return "Rent{id=" + id + ", status=" + status + "}";
    }
}
