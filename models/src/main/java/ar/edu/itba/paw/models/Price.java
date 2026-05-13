package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Currency;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name="prices")
public class Price {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "prices_id_seq")
    @SequenceGenerator(sequenceName = "prices_id_seq", name = "prices_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "price_from", nullable = false)
    private LocalDate priceFrom;

    @Column(name = "price_to", nullable = false)
    private LocalDate priceTo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(length = 3, nullable = false)
    private Currency currency;

    @Column(name = "inserted_at", nullable = false, insertable = false, updatable = false)
    private Instant insertedAt;

    /* package */ Price() {
        // Para Hibernate
    }

    public Price(final Product product, final BigDecimal amount, final Currency currency,
                 final LocalDate priceFrom, final LocalDate priceTo) {
        this.priceFrom = priceFrom;
        this.priceTo = priceTo;
        this.product = product;
        this.amount = amount;
        this.currency = currency;
    }

    /** Test-only constructor — sets id and all fields without Hibernate lifecycle. */
    public Price(final Long id, final Long productId, final BigDecimal amount, final Currency currency,
                 final LocalDate priceFrom, final LocalDate priceTo, final Instant insertedAt) {
        this.id = id;
        this.productId = productId;
        this.amount = amount;
        this.currency = currency;
        this.priceFrom = priceFrom;
        this.priceTo = priceTo;
        this.insertedAt = insertedAt;
    }

    public Long getId() { return id; }
    public LocalDate getPriceFrom() { return priceFrom; }
    public LocalDate getPriceTo() { return priceTo; }
    public Product getProduct() { return product; }
    public Long getProductId() { return product.getId(); }
    public BigDecimal getAmount() { return amount; }
    public Currency getCurrency() { return currency; }
    public Instant getInsertedAt() { return insertedAt; }
    public boolean isSpecial() { return priceTo != null; }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Price)) return false;
        final Price other = (Price) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Price{id=" + id + ", productId=" + (product != null ? product.getId() : null) + ", amount=" + amount + ", currency=" + currency
                + ", priceFrom=" + priceFrom + ", priceTo=" + priceTo + "}";
    }
}
