package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Currency;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Repository
public class PriceHibernateDao implements PriceDao {

    @PersistenceContext
    private EntityManager em;


    @Override
    public Price createPrice(final Product product, final BigDecimal amount, final Currency currency, final LocalDate priceFrom, final LocalDate priceTo) {
        final Price price = new Price(product, amount, currency, priceFrom, priceTo);
        em.persist(price);
        return price;
    }

    @Override
    public List<Price> findByProductId(final Long productId) {
        return em.createQuery("FROM Price p WHERE p.product.id = :productId ORDER BY p.priceFrom ASC", Price.class)
                .setParameter("productId", productId)
                .getResultList();
    }

    @Override
    public Optional<Price> findCurrentByProductId(final Long productId) {
        final List<Price> results = em.createQuery(
                        "FROM Price p WHERE p.product.id = :productId " +
                                "AND p.priceFrom <= CURRENT_DATE " +
                                "AND (p.priceTo IS NULL OR p.priceTo >= CURRENT_DATE) " +
                                "ORDER BY CASE WHEN p.priceTo IS NOT NULL THEN 1 ELSE 0 END DESC, p.insertedAt DESC",
                        Price.class
                )
                .setParameter("productId", productId)
                .setMaxResults(1)
                .getResultList();

        return results.stream().findFirst();
    }

//    //ETSTA VERSION LA DEJO X SI NO ANDA LA DE ABAJO, PORQUE en JPQL no siempre está permitido usar ORDER BY dentro de subqueries, según versión/proveedor. Hibernate a veces lo tolera, pero JPA estándar no lo garantiza.
//    @Override
//    public List<Price> findCurrentByProductIds(final Collection<Long> productIds) {
//        if (productIds == null || productIds.isEmpty()) {
//            return Collections.emptyList();
//        }
//
//        final List<Price> candidates = em.createQuery(
//                        "FROM Price p WHERE p.productId IN :productIds " +
//                                "AND p.priceFrom <= CURRENT_DATE " +
//                                "AND (p.priceTo IS NULL OR p.priceTo >= CURRENT_DATE)",
//                        Price.class
//                )
//                .setParameter("productIds", productIds)
//                .getResultList();
//
//        return candidates.stream()
//                .collect(Collectors.groupingBy(Price::getProductId))
//                .values()
//                .stream()
//                .map(prices -> prices.stream()
//                        .max(Comparator
//                                .comparing((Price p) -> p.getPriceTo() != null)
//                                .thenComparing(Price::getInsertedAt))
//                        .orElseThrow())
//                .collect(Collectors.toList());
//    }

    @Override
    public List<Price> findCurrentByProductIds(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }

        final List<Price> candidates = em.createQuery(
                        "FROM Price p " +
                                "WHERE p.product.id IN :productIds " +
                                "AND p.priceFrom <= CURRENT_DATE " +
                                "AND (p.priceTo IS NULL OR p.priceTo >= CURRENT_DATE)",
                        Price.class
                )
                .setParameter("productIds", productIds)
                .getResultList();

        final Map<Long, Price> best = new HashMap<>();
        for (final Price p : candidates) {
            final Price current = best.get(p.getProductId());
            if (current == null || isBetterEffectivePrice(p, current)) {
                best.put(p.getProductId(), p);
            }
        }
        return new ArrayList<>(best.values());
    }

    private static boolean isBetterEffectivePrice(final Price candidate, final Price current) {
        final boolean candidateIsSpecial = candidate.getPriceTo() != null;
        final boolean currentIsSpecial = current.getPriceTo() != null;
        if (candidateIsSpecial != currentIsSpecial) {
            return candidateIsSpecial;
        }
        return candidate.getInsertedAt().isAfter(current.getInsertedAt());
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
    public Optional<Price> findEffectiveDefaultPrice(final Long productId) {
        final List<Price> results = em.createQuery(
                        "FROM Price p WHERE p.product.id = :productId " +
                                "AND p.priceTo IS NULL " +
                                "ORDER BY p.insertedAt DESC", Price.class)
                .setParameter("productId", productId)
                .setMaxResults(1)
                .getResultList();
        return results.stream().findFirst();
    }

    //ESTA PUEDE LLEGAR A TENER PROBLEMAS, LA VOY A TENER QUE CAMBIAR EN ESE CASO
    @Override
    public List<Price> findCurrentEffectiveSpecialPrices(final Long productId) {
        return em.createQuery(
                        "FROM Price p " +
                                "WHERE p.product.id = :productId " +
                                "AND p.priceTo IS NOT NULL " +
                                "AND p.priceTo >= CURRENT_DATE " +
                                "AND p.insertedAt = (" +
                                "   SELECT MAX(p2.insertedAt) FROM Price p2 " +
                                "   WHERE p2.product.id = p.product.id " +
                                "   AND p2.priceFrom = p.priceFrom " +
                                "   AND p2.priceTo = p.priceTo " +
                                "   AND p2.priceTo IS NOT NULL" +
                                ") " +
                                "ORDER BY p.priceFrom ASC",
                        Price.class
                )
                .setParameter("productId", productId)
                .getResultList();
    }

}
