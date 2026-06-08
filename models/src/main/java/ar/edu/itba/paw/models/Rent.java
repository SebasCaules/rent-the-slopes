package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.PaymentMethod;
import ar.edu.itba.paw.models.enums.PaymentPreference;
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

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "payment_image_id")
    private Image paymentImage;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "price_id")
    private Price price;

    @Column(name = "reminder_sent", nullable = false)
    private boolean reminderSent;

    @Column(name = "return_reminder_sent", nullable = false)
    private boolean returnReminderSent;

    @Column(name = "total_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 3)
    private Currency currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 16)
    private PaymentMethod paymentMethod;

    // Snapshot of the payment methods the provider offered for the product when this rent was created.
    // The provider can edit the product later, but the rent keeps what was offered at booking time.
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_preference", nullable = false, length = 16)
    private PaymentPreference paymentPreference;

    // Snapshot of the pickup spot the renter chose at booking time. Nullable: old rents pre-date this field.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pickup_spot_id")
    private PickupSpot selectedPickupSpot;

    protected Rent() {}

    public Rent(final Product product, final Block block, final User renter,
                final BigDecimal totalPrice, final Currency currency,
                final PaymentPreference paymentPreference,
                final PickupSpot selectedPickupSpot) {
        this.product = product;
        this.block = block;
        this.renter = renter;
        this.status = RentStatus.PENDING;
        this.reminderSent = false;
        this.returnReminderSent = false;
        this.totalPrice = totalPrice;
        this.currency = currency;
        this.paymentMethod = PaymentMethod.UPLOAD;
        this.paymentPreference = paymentPreference;
        this.selectedPickupSpot = selectedPickupSpot;
    }

    public Long getId() { return id; }
    public Product getProduct() { return product; }
    public Block getBlock() { return block; }
    public User getRenter() { return renter; }
    public RentStatus getStatus() { return status; }

    // Controlled mutation point for the rent state machine. The transition guard (which status may
    // move to which) lives in the service layer; this only applies the already-validated new status
    // to the managed entity so Hibernate persists it on flush — no bulk UPDATE + re-read needed.
    public void setStatus(final RentStatus status) { this.status = status; }
    public Image getPaymentImage() { return paymentImage; }
    public Price getPrice() { return price; }
    public boolean isReminderSent() { return reminderSent; }
    public boolean isReturnReminderSent() { return returnReminderSent; }
    public BigDecimal getTotalPrice() { return totalPrice; }
    public Currency getCurrency() { return currency; }
    public PaymentPreference getPaymentPreference() { return paymentPreference; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public PickupSpot getSelectedPickupSpot() { return selectedPickupSpot; }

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
