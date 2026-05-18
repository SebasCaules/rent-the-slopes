package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Currency;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
public class PriceJpaDao implements PriceDao {

    @PersistenceContext
    private EntityManager em;


    @Override
    public Price createPrice(final Long productId, final BigDecimal amount, final Currency currency, final LocalDate priceFrom, final LocalDate priceTo) {
        final Product product = em.getReference(Product.class, productId);
        final Price price = new Price(product, amount, currency, priceFrom, priceTo);
        em.persist(price);
        return price;
    }

    @Override
    public List<Price> findEffectiveByProductIds(final Collection<Long> productIds, final LocalDate at) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }

        final List<Price> candidates = em.createQuery(
                        "FROM Price p " +
                                "WHERE p.product.id IN :productIds " +
                                "AND p.priceFrom <= :atDate " +
                                "AND (p.priceTo IS NULL OR p.priceTo >= :atDate)",
                        Price.class
                )
                .setParameter("productIds", productIds)
                .setParameter("atDate", at)
                .getResultList();

        return new ArrayList<>(candidates.stream()
                .collect(Collectors.toMap(
                        Price::getProductId,
                        p -> p,
                        java.util.function.BinaryOperator.maxBy(Price.EFFECTIVE_ORDER)))
                .values());
    }

    @Override
    public List<Price> findAllCurrentPrices(final Long productId) {
        return em.createQuery(
                        "FROM Price p WHERE p.product.id = :productId " +
                                "AND (p.priceTo IS NULL OR p.priceTo >= CURRENT_DATE) " +
                                "ORDER BY p.priceFrom ASC", Price.class)
                .setParameter("productId", productId)
                .getResultList();
    }

    @Override
    public List<Price> findOverlappingPrices(final Long productId, final LocalDate startDate, final LocalDate endDate) {
        return em.createQuery(
                        "FROM Price p WHERE p.product.id = :productId " +
                                "AND p.priceFrom <= :endDate " +
                                "AND (p.priceTo IS NULL OR p.priceTo >= :startDate) " +
                                "ORDER BY p.insertedAt ASC", Price.class)
                .setParameter("productId", productId)
                .setParameter("startDate", startDate)
                .setParameter("endDate", endDate)
                .getResultList();
    }

    @Override
    public Map<Long, List<Price>> findOverlappingPricesByProductIds(
            final Collection<Long> productIds, final LocalDate startDate, final LocalDate endDate) {
        if (productIds == null || productIds.isEmpty()) return Collections.emptyMap();

        final List<Price> prices = em.createQuery(
                        "FROM Price p WHERE p.product.id IN :productIds " +
                                "AND p.priceFrom <= :endDate " +
                                "AND (p.priceTo IS NULL OR p.priceTo >= :startDate) " +
                                "ORDER BY p.insertedAt ASC", Price.class)
                .setParameter("productIds", productIds)
                .setParameter("startDate", startDate)
                .setParameter("endDate", endDate)
                .getResultList();

        return prices.stream().collect(Collectors.groupingBy(Price::getProductId));
    }

}
