package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.CatalogOrderBy;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.OrderDirection;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Repository
public class ProductJpaDao implements ProductDao {

    @PersistenceContext
    private EntityManager em;

    private static final String EFFECTIVE_PRICE_JOIN =
            " INNER JOIN prices pr ON pr.id = ("
            + "SELECT id FROM prices WHERE product_id = p.id"
            + " AND price_from <= CURRENT_DATE AND (price_to IS NULL OR price_to >= CURRENT_DATE)"
            + " ORDER BY CASE WHEN price_to IS NOT NULL THEN 1 ELSE 0 END DESC, inserted_at DESC LIMIT 1)";

    private static final String EFFECTIVE_PRICE_JPQL =
            "FROM Price p WHERE p.product.id IN :ids " +
            "AND p.priceFrom <= CURRENT_DATE AND (p.priceTo IS NULL OR p.priceTo >= CURRENT_DATE)";

    @Override
    public Product createProduct(final Long providerId, final String title, final String description,
                                 final ar.edu.itba.paw.models.enums.Location location,
                                 final Condition condition, final Size size,
                                 final String brand,
                                 final ar.edu.itba.paw.models.enums.Gender gender,
                                 final Category category) {
        final Product product = new Product(null, providerId, title, description, location, condition,
                size, brand, gender, category, ProductStatus.ACTIVE,
                Collections.emptyList(), Collections.emptyList());
        em.persist(product);
        return product;
    }

    @Override
    public Optional<Product> findById(final Long productId) {
        return Optional.ofNullable(em.find(Product.class, productId));
    }

    @Override
    public List<Product> findByProvider(final Long providerId) {
        @SuppressWarnings("unchecked")
        final List<Number> ids = em.createNativeQuery(
                "SELECT p.id FROM products p" + EFFECTIVE_PRICE_JOIN +
                " WHERE p.provider_id = :pid AND p.status != :deleted ORDER BY p.id ASC")
                .setParameter("pid", providerId)
                .setParameter("deleted", ProductStatus.DELETED.name())
                .getResultList();
        return fetchProductsWithPrices(toIds(ids));
    }

    @Override
    public Page<Product> findByProvider(final Long providerId, final int pageNumber, final int pageSize) {
        final Long total = em.createQuery(
                "SELECT COUNT(p) FROM Product p WHERE p.providerId = :pid AND p.status != :deleted",
                Long.class)
                .setParameter("pid", providerId)
                .setParameter("deleted", ProductStatus.DELETED)
                .getSingleResult();

        @SuppressWarnings("unchecked")
        final List<Number> ids = em.createNativeQuery(
                "SELECT p.id FROM products p" + EFFECTIVE_PRICE_JOIN +
                " WHERE p.provider_id = :pid AND p.status != :deleted ORDER BY p.id ASC")
                .setParameter("pid", providerId)
                .setParameter("deleted", ProductStatus.DELETED.name())
                .setFirstResult((pageNumber - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        return new Page<>(fetchProductsWithPrices(toIds(ids)), pageNumber, pageSize, total);
    }

    @Override
    public Page<Product> findAllPaginated(final int pageNumber, final int pageSize) {
        final Long total = em.createQuery("SELECT COUNT(p) FROM Product p", Long.class).getSingleResult();

        @SuppressWarnings("unchecked")
        final List<Number> ids = em.createNativeQuery(
                "SELECT p.id FROM products p" + EFFECTIVE_PRICE_JOIN +
                " ORDER BY p.id DESC")
                .setFirstResult((pageNumber - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        return new Page<>(fetchProductsWithPrices(toIds(ids)), pageNumber, pageSize, total);
    }

    @Override
    public Optional<Product> updateProduct(final Long productId, final String title, final String description,
                                           final ar.edu.itba.paw.models.enums.Location location,
                                           final Condition condition, final Size size,
                                           final String brand,
                                           final ar.edu.itba.paw.models.enums.Gender gender,
                                           final Category category,
                                           final ProductStatus status) {
        em.createQuery(
                "UPDATE Product p SET p.title = :title, p.description = :description, " +
                "p.location = :location, p.condition = :condition, p.size = :size, " +
                "p.brand = :brand, p.gender = :gender, p.category = :category, " +
                "p.status = :status WHERE p.id = :id")
                .setParameter("title", title)
                .setParameter("description", description)
                .setParameter("location", location)
                .setParameter("condition", condition)
                .setParameter("size", size)
                .setParameter("brand", brand)
                .setParameter("gender", gender)
                .setParameter("category", category)
                .setParameter("status", status)
                .setParameter("id", productId)
                .executeUpdate();
        return findById(productId);
    }

    @Override
    public void updateStatus(final Long productId, final ProductStatus status) {
        em.createQuery("UPDATE Product p SET p.status = :status WHERE p.id = :id")
                .setParameter("status", status)
                .setParameter("id", productId)
                .executeUpdate();
    }

    @Override
    public boolean existsById(final Long productId) {
        final Long count = em.createQuery("SELECT COUNT(p) FROM Product p WHERE p.id = :id", Long.class)
                .setParameter("id", productId)
                .getSingleResult();
        return count > 0;
    }

    @Override
    public List<Product> findByIds(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }
        final List<Long> ids = new ArrayList<>(productIds);

        final List<Product> products = em.createQuery(
                "FROM Product p WHERE p.id IN :ids AND p.status != :deleted", Product.class)
                .setParameter("ids", ids)
                .setParameter("deleted", ProductStatus.DELETED)
                .getResultList();

        if (products.isEmpty()) {
            return Collections.emptyList();
        }

        final List<Long> loadedIds = products.stream().map(Product::getId).collect(Collectors.toList());
        final Map<Long, Price> priceByProductId = loadEffectivePricesMap(loadedIds);

        return products.stream()
                .map(p -> buildProductWithPrice(p, priceByProductId.get(p.getId())))
                .collect(Collectors.toList());
    }

    @Override
    public Page<Product> findByCriteria(final CatalogCriteria criteria) {
        final List<Object> whereParams = new ArrayList<>();
        final String where = buildWhereClause(criteria, whereParams);

        final Query countQuery = em.createNativeQuery(
                "SELECT COUNT(*) FROM products p" + buildPricesJoinForCount(criteria) + where);
        for (int i = 0; i < whereParams.size(); i++) {
            countQuery.setParameter(i + 1, whereParams.get(i));
        }
        final long total = ((Number) countQuery.getSingleResult()).longValue();

        final Query idsQuery = em.createNativeQuery(
                "SELECT p.id FROM products p" + EFFECTIVE_PRICE_JOIN +
                buildPriceJoinIfNeeded(criteria) + where + buildOrderClause(criteria));
        for (int i = 0; i < whereParams.size(); i++) {
            idsQuery.setParameter(i + 1, whereParams.get(i));
        }
        idsQuery.setFirstResult((criteria.getPageNumber() - 1) * criteria.getPageSize());
        idsQuery.setMaxResults(criteria.getPageSize());

        @SuppressWarnings("unchecked")
        final List<Number> rawIds = idsQuery.getResultList();
        final List<Long> ids = toIds(rawIds);

        return new Page<>(fetchProductsWithPrices(ids), criteria.getPageNumber(), criteria.getPageSize(), total);
    }

    private List<Product> fetchProductsWithPrices(final List<Long> ids) {
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }

        final List<Product> products = em.createQuery(
                "FROM Product p WHERE p.id IN :ids", Product.class)
                .setParameter("ids", ids)
                .getResultList();

        if (products.isEmpty()) {
            return Collections.emptyList();
        }

        final Map<Long, Price> priceByProductId = loadEffectivePricesMap(ids);
        final Map<Long, Product> productById = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));

        return ids.stream()
                .map(productById::get)
                .filter(Objects::nonNull)
                .map(p -> buildProductWithPrice(p, priceByProductId.get(p.getId())))
                .collect(Collectors.toList());
    }

    private Map<Long, Price> loadEffectivePricesMap(final List<Long> ids) {
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        final List<Price> prices = em.createQuery(EFFECTIVE_PRICE_JPQL, Price.class)
                .setParameter("ids", ids)
                .getResultList();
        final Map<Long, Price> best = new HashMap<>();
        for (final Price p : prices) {
            final Price current = best.get(p.getProductId());
            if (current == null || isBetterEffectivePrice(p, current)) {
                best.put(p.getProductId(), p);
            }
        }
        return best;
    }

    private static boolean isBetterEffectivePrice(final Price candidate, final Price current) {
        final boolean candidateIsSpecial = candidate.getPriceTo() != null;
        final boolean currentIsSpecial = current.getPriceTo() != null;
        if (candidateIsSpecial != currentIsSpecial) {
            return candidateIsSpecial;
        }
        return candidate.getInsertedAt().isAfter(current.getInsertedAt());
    }

    private static Product buildProductWithPrice(final Product p, final Price price) {
        return new Product(p.getId(), p.getProviderId(), p.getTitle(), p.getDescription(),
                p.getLocation(), p.getCondition(), p.getSize(), p.getBrand(),
                p.getGender(), p.getCategory(), p.getStatus(),
                Collections.emptyList(),
                price != null ? Collections.singletonList(price) : Collections.emptyList());
    }

    private static List<Long> toIds(final List<Number> numbers) {
        return numbers.stream().map(Number::longValue).collect(Collectors.toList());
    }

    private static String buildPricesJoinForCount(final CatalogCriteria criteria) {
        if (criteria.getCurrencies().isEmpty()) return "";
        return " INNER JOIN prices pr ON pr.product_id = p.id"
                + " AND pr.price_from <= CURRENT_DATE AND (pr.price_to IS NULL OR pr.price_to > CURRENT_DATE)";
    }

    private static String buildPriceJoinIfNeeded(final CatalogCriteria criteria) {
        if (criteria.getOrderBy() != CatalogOrderBy.PRICE) return "";
        return " LEFT JOIN exchange_rates er"
                + " ON er.from_currency = pr.currency AND er.to_currency = 'USD'";
    }

    private static String buildOrderClause(final CatalogCriteria criteria) {
        final CatalogOrderBy orderBy = criteria.getOrderBy() != null ? criteria.getOrderBy() : CatalogOrderBy.TITLE;
        final OrderDirection direction = criteria.getDirection() != null ? criteria.getDirection() : OrderDirection.ASC;
        final String dir = direction.name();

        final String expr;
        switch (orderBy) {
            case CONDITION:
                expr = "CASE p.condition"
                        + " WHEN 'NEW' THEN 1"
                        + " WHEN 'LIKE_NEW' THEN 2"
                        + " WHEN 'GOOD' THEN 3"
                        + " WHEN 'FAIR' THEN 4"
                        + " END";
                break;
            case PRICE:
                expr = "pr.amount * COALESCE(er.rate, 1.0)";
                break;
            case TITLE:
            default:
                expr = "p.title";
                break;
        }
        return " ORDER BY " + expr + " " + dir + ", p.id ASC";
    }

    private static String buildWhereClause(final CatalogCriteria criteria, final List<Object> params) {
        final StringBuilder where = new StringBuilder(" WHERE p.status = ?");
        params.add(ProductStatus.ACTIVE.name());

        if (!criteria.getLocations().isEmpty()) {
            where.append(" AND p.location IN (").append(placeholders(criteria.getLocations().size())).append(")");
            criteria.getLocations().forEach(l -> params.add(l.name()));
        }
        appendCategoryFiltersClause(where, params, criteria.getCategoryFilters());
        if (!criteria.getGenders().isEmpty()) {
            where.append(" AND p.gender IN (").append(placeholders(criteria.getGenders().size())).append(")");
            criteria.getGenders().forEach(g -> params.add(g.name()));
        }
        if (!criteria.getConditions().isEmpty()) {
            where.append(" AND p.condition IN (").append(placeholders(criteria.getConditions().size())).append(")");
            criteria.getConditions().forEach(c -> params.add(c.name()));
        }
        if (!criteria.getCurrencies().isEmpty()) {
            where.append(" AND pr.currency IN (").append(placeholders(criteria.getCurrencies().size())).append(")");
            criteria.getCurrencies().forEach(c -> params.add(c.name()));
        }
        if (criteria.getQuery() != null && !criteria.getQuery().isBlank()) {
            where.append(" AND LOWER(p.title) LIKE LOWER(?)");
            params.add("%" + criteria.getQuery().trim() + "%");
        }
        return where.toString();
    }

    private static void appendCategoryFiltersClause(final StringBuilder where, final List<Object> params,
                                                     final Map<Category, Set<Size>> categoryFilters) {
        if (categoryFilters == null || categoryFilters.isEmpty()) {
            return;
        }
        where.append(" AND (");
        boolean first = true;
        for (final Map.Entry<Category, Set<Size>> entry : categoryFilters.entrySet()) {
            if (!first) {
                where.append(" OR ");
            }
            first = false;
            final Category category = entry.getKey();
            final Set<Size> sizes = entry.getValue();
            if (sizes == null || sizes.isEmpty()) {
                where.append("p.category = ?");
                params.add(category.name());
            } else {
                where.append("(p.category = ? AND p.size IN (")
                     .append(placeholders(sizes.size()))
                     .append("))");
                params.add(category.name());
                sizes.forEach(s -> params.add(s.name()));
            }
        }
        where.append(")");
    }

    private static String placeholders(final int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }
}
