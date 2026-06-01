package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Currency;

import javax.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.Objects;

@Entity
@Table(name="prices")
public class Price {

    /**
     * Orden canónico para elegir el precio efectivo entre candidatos del mismo producto que cubren
     * una fecha dada. Fuente única de verdad de la precedencia precio-default ↔ precio-especial:
     * usado por {@code PriceJpaDao.findEffectiveByProductIds}, {@code PriceServiceImpl.selectEffectivePrice}
     * y {@code ProductServiceImpl.computeRentPrice}. Usar con {@code .max(...)} / {@code BinaryOperator.maxBy(...)}.
     *
     * Reglas (de mayor a menor prioridad):
     *   1. Especial ({@code priceTo != null}) SIEMPRE le gana al default ({@code priceTo == null}).
     *      Esto desempata antes de mirar {@code insertedAt}, por lo que un especial cuyo rango cubre
     *      la fecha gana al default aunque ambos se hayan insertado en la misma transacción (mismo
     *      {@code insertedAt}). Sin esta prioridad, el default podía pisar al especial — bug de demo TP1.
     *   2. Entre dos filas del mismo tipo, gana el {@code insertedAt} más reciente (última edición).
     *   3. Desempate final determinístico por {@code id} (mayor primero), para que el resultado nunca
     *      dependa del orden de inserción / iteración cuando dos filas comparten tipo e {@code insertedAt}.
     */
    public static final Comparator<Price> EFFECTIVE_ORDER =
            Comparator.comparing(Price::isSpecial)
                      .thenComparing(Price::getInsertedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                      .thenComparing(Price::getId, Comparator.nullsFirst(Comparator.naturalOrder()));

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "price_from", nullable = false)
    private LocalDate priceFrom;

    @Column(name = "price_to")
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
