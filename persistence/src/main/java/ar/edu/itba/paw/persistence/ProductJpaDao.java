package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.PriceRange;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.CatalogOrderBy;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.OrderDirection;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.persistence.dto.RentTotalSummary;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.LockModeType;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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

    // "* 1.0" coerces SMALLINT to float — same rationale as ReviewJpaDao (JPQL_RATING_AVG local).
    // Both must be updated together if the `rating` column type changes.
    private static final String AVG_RATING_SUBQUERY =
            "(SELECT COALESCE(AVG(rv.rating * 1.0), 0)"
            + "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id"
            + "  WHERE rt.product_id = p.id)";

    @Override
    public Product createProduct(final Long providerId, final String title, final String description,
                                 final Long locationId,
                                 final Condition condition, final Size size,
                                 final String brand,
                                 final ar.edu.itba.paw.models.enums.Gender gender,
                                 final Category category,
                                 final ProductStatus status) {
        final User provider = em.getReference(User.class, providerId);
        final Location location = em.getReference(Location.class, locationId);
        final Product product = new Product(null, provider, title, description, location, condition,
                size, brand, gender, category, status,
                Collections.emptyList(), null, null, Collections.emptyList());
        em.persist(product);
        return product;
    }

    @Override
    public Optional<Product> findById(final Long productId) {
        return Optional.ofNullable(em.find(Product.class, productId));
    }

    @Override
    public Optional<Product> findByIdForUpdate(final Long productId) {
        // PESSIMISTIC_WRITE -> SELECT ... FOR UPDATE on the product row, serializing concurrent
        // booking creations for the same product (HSQLDB and PostgreSQL both support it).
        return Optional.ofNullable(em.find(Product.class, productId, LockModeType.PESSIMISTIC_WRITE));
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
        return loadProducts(toIds(ids));
    }

    @Override
    public Page<Product> findByProvider(final Long providerId, final int pageNumber, final int pageSize) {
        final Long total = em.createQuery(
                "SELECT COUNT(p) FROM Product p WHERE p.provider.id = :pid AND p.status != :deleted",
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

        return new Page<>(loadProducts(toIds(ids)), pageNumber, pageSize, total);
    }

    @Override
    public Page<Product> findByProvider(final Long providerId, final List<ProductStatus> statuses,
                                        final List<Category> categories, final String query,
                                        final int pageNumber, final int pageSize) {
        final StringBuilder where = new StringBuilder(
                " WHERE p.provider.id = :providerId AND p.status <> :deleted");
        if (statuses != null && !statuses.isEmpty()) {
            where.append(" AND p.status IN :statuses");
        }
        if (categories != null && !categories.isEmpty()) {
            where.append(" AND p.category IN :categories");
        }
        final boolean hasQuery = query != null && !query.isBlank();
        final String escapedQuery;
        if (hasQuery) {
            escapedQuery = "%" + query.trim()
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_") + "%";
            where.append(" AND LOWER(p.title) LIKE LOWER(:title) ESCAPE '\\'");
        } else {
            escapedQuery = null;
        }

        final javax.persistence.TypedQuery<Long> countQuery = em.createQuery(
                "SELECT COUNT(p) FROM Product p" + where, Long.class);
        applyProviderParams(countQuery, providerId, statuses, categories, hasQuery, escapedQuery);
        final long total = countQuery.getSingleResult();

        final javax.persistence.TypedQuery<Long> idsQuery = em.createQuery(
                "SELECT p.id FROM Product p" + where + " ORDER BY p.id ASC", Long.class);
        applyProviderParams(idsQuery, providerId, statuses, categories, hasQuery, escapedQuery);
        idsQuery.setFirstResult((pageNumber - 1) * pageSize);
        idsQuery.setMaxResults(pageSize);
        final List<Long> ids = idsQuery.getResultList();

        return new Page<>(loadProducts(ids), pageNumber, pageSize, total);
    }

    private static void applyProviderParams(final javax.persistence.TypedQuery<?> q,
                                            final Long providerId,
                                            final List<ProductStatus> statuses,
                                            final List<Category> categories,
                                            final boolean hasQuery,
                                            final String escapedQuery) {
        q.setParameter("providerId", providerId);
        q.setParameter("deleted", ProductStatus.DELETED);
        if (statuses != null && !statuses.isEmpty()) {
            q.setParameter("statuses", statuses);
        }
        if (categories != null && !categories.isEmpty()) {
            q.setParameter("categories", categories);
        }
        if (hasQuery) {
            q.setParameter("title", escapedQuery);
        }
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

        return new Page<>(loadProducts(toIds(ids)), pageNumber, pageSize, total);
    }

    @Override
    public Optional<Product> updateProduct(final Long productId, final String title, final String description,
                                           final Long locationId,
                                           final Condition condition, final Size size,
                                           final String brand,
                                           final ar.edu.itba.paw.models.enums.Gender gender,
                                           final Category category,
                                           final ProductStatus status) {
        final Location location = em.getReference(Location.class, locationId);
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
    public int updateStatusForLocation(final Long locationId, final ProductStatus from,
                                       final ProductStatus to) {
        return em.createQuery(
                "UPDATE Product p SET p.status = :to"
                        + " WHERE p.location.id = :locationId AND p.status = :from")
                .setParameter("to", to)
                .setParameter("from", from)
                .setParameter("locationId", locationId)
                .executeUpdate();
    }

    @Override
    public int updateStatusAndSnapshot(final Long productId, final ProductStatus newStatus,
                                       final ProductStatus statusBeforeReview,
                                       final ProductStatus expectedCurrent) {
        return em.createQuery(
                "UPDATE Product p SET p.status = :newStatus, p.statusBeforeReview = :snap"
                        + " WHERE p.id = :id AND p.status = :expected")
                .setParameter("newStatus", newStatus)
                .setParameter("snap", statusBeforeReview)
                .setParameter("id", productId)
                .setParameter("expected", expectedCurrent)
                .executeUpdate();
    }

    @Override
    public void clearStatusBeforeReview(final Long productId) {
        em.createQuery("UPDATE Product p SET p.statusBeforeReview = NULL WHERE p.id = :id")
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
        return em.createQuery(
                "FROM Product p WHERE p.id IN :ids AND p.status != :deleted", Product.class)
                .setParameter("ids", new ArrayList<>(productIds))
                .setParameter("deleted", ProductStatus.DELETED)
                .getResultList();
    }

    @Override
    public Set<Long> findProductIdsCreatedBefore(final Collection<Long> productIds, final LocalDateTime cutoff) {
        if (productIds == null || productIds.isEmpty()) return Collections.emptySet();
        final List<Long> ids = em.createQuery(
                "SELECT p.id FROM Product p " +
                "WHERE p.id IN :productIds " +
                "AND p.createdAt < :cutoff",
                Long.class)
                .setParameter("productIds", new ArrayList<>(productIds))
                .setParameter("cutoff", cutoff)
                .getResultList();
        return new LinkedHashSet<>(ids);
    }

    @Override
    public Page<Product> findByCriteria(final CatalogCriteria criteria) {
        final ParamMap whereParams = new ParamMap();
        final String where = buildWhereClause(criteria, whereParams);

        final Query countQuery = em.createNativeQuery(
                "SELECT COUNT(*) FROM products p" + buildPricesJoinForCount(criteria) + where);
        whereParams.bind(countQuery);
        final long total = ((Number) countQuery.getSingleResult()).longValue();

        // Clamp an out-of-range page to the last available page in a single pass: the count is
        // already known, so the offset can be fixed here before the ids query runs, instead of the
        // caller re-running the whole search (count + ids + hydrate) a second time. The lower bound
        // (page >= 1) is already normalized by the service.
        final int pageSize = criteria.getPageSize();
        final int lastPage = total == 0 ? 1 : (int) Math.ceil((double) total / pageSize);
        final int pageNumber = Math.min(criteria.getPageNumber(), lastPage);

        final Query idsQuery = em.createNativeQuery(
                "SELECT p.id FROM products p" + EFFECTIVE_PRICE_JOIN +
                buildPriceJoinIfNeeded(criteria) + where + buildOrderClause(criteria));
        whereParams.bind(idsQuery);
        idsQuery.setFirstResult((pageNumber - 1) * pageSize);
        idsQuery.setMaxResults(pageSize);

        @SuppressWarnings("unchecked")
        final List<Number> rawIds = idsQuery.getResultList();
        final List<Long> ids = toIds(rawIds);

        return new Page<>(loadProducts(ids), pageNumber, pageSize, total);
    }

    // Per-(product, day) effective-price selection ranked with the exact Price.EFFECTIVE_ORDER precedence
    // — special (price_to NOT NULL) over default, then most recent inserted_at, then highest id — picked
    // via ROW_NUMBER() OVER (PARTITION BY product, day) so rn = 1 is the effective row of each day.
    //
    // PostgreSQL-specific by design: uses generate_series for the day range and a PARTITION BY window
    // function, neither of which HSQLDB 2.3.1 (the test DB) supports. The cátedra granted an explicit
    // exception to use these and to skip the HSQLDB persistence test for this method. The CTE skeleton
    // is the basis for the future TOTAL_PRICE sort, which swaps `WHERE p.id IN (...)` for the criteria
    // WHERE and adds `ORDER BY usd_total ... LIMIT/OFFSET`.
    @Override
    public Map<Long, RentTotalSummary> computeRentTotals(final Collection<Long> productIds,
                                                         final LocalDate from, final LocalDate to) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        final List<Long> ids = new ArrayList<>(productIds);

        final StringBuilder idList = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                idList.append(", ");
            }
            idList.append(":id").append(i);
        }

        final String sql =
                "WITH days AS ("
                // CAST(... AS date), not the ::date shorthand: Hibernate's native-query parser reads the
                // second colon of `::` as the start of a named parameter and leaves a stray ':' in the SQL,
                // which PostgreSQL rejects with "syntax error at or near ':'".
                + "  SELECT CAST(generate_series(CAST(:from AS date), CAST(:to AS date), INTERVAL '1 day') AS date) AS day"
                + "),"
                + "ranked AS ("
                + "  SELECT p.id AS product_id, pr.amount, pr.currency,"
                + "         ROW_NUMBER() OVER ("
                + "             PARTITION BY p.id, d.day"
                + "             ORDER BY CASE WHEN pr.price_to IS NOT NULL THEN 1 ELSE 0 END DESC,"
                + "                      pr.inserted_at DESC, pr.id DESC) AS rn"
                + "  FROM products p"
                + "  CROSS JOIN days d"
                + "  JOIN prices pr ON pr.product_id = p.id"
                + "      AND pr.price_from <= d.day"
                + "      AND (pr.price_to IS NULL OR pr.price_to >= d.day)"
                + "  WHERE p.id IN (" + idList + ")"
                + ")"
                + " SELECT product_id, SUM(amount) AS total, MIN(currency) AS currency"
                + " FROM ranked WHERE rn = 1 GROUP BY product_id";

        final Query query = em.createNativeQuery(sql);
        query.setParameter("from", from);
        query.setParameter("to", to);
        for (int i = 0; i < ids.size(); i++) {
            query.setParameter("id" + i, ids.get(i));
        }

        @SuppressWarnings("unchecked")
        final List<Object[]> rows = query.getResultList();
        final Map<Long, RentTotalSummary> result = new LinkedHashMap<>();
        for (final Object[] row : rows) {
            final long productId = ((Number) row[0]).longValue();
            final BigDecimal total = (BigDecimal) row[1];
            // currency is stored as the enum name() in a VARCHAR(3) column. By domain invariant a product
            // has a single currency, so MIN(currency) == the first effective day's currency.
            final Currency currency = Currency.valueOf((String) row[2]);
            result.put(productId, new RentTotalSummary(productId, total, currency));
        }
        return result;
    }

    private List<Product> loadProducts(final List<Long> ids) {
        if (ids.isEmpty()) return Collections.emptyList();
        // 1+1 pagination: hydrate provider and location in a single JOIN FETCH so catalog
        // renderers (cards listing provider name / city) don't trigger N+1 lazy loads.
        final List<Product> products = em.createQuery(
                "FROM Product p " +
                "JOIN FETCH p.provider " +
                "JOIN FETCH p.location " +
                "WHERE p.id IN :ids", Product.class)
                .setParameter("ids", ids)
                .getResultList();
        final Map<Long, Product> productById = products.stream()
                .collect(Collectors.toMap(Product::getId, p -> p));
        return ids.stream().map(productById::get).filter(Objects::nonNull).collect(Collectors.toList());
    }

    private static List<Long> toIds(final List<Number> numbers) {
        return numbers.stream().map(Number::longValue).collect(Collectors.toList());
    }

    private static String buildPricesJoinForCount(final CatalogCriteria criteria) {
        if (criteria.getCurrencies().isEmpty()) return "";
        return " INNER JOIN prices pr ON pr.product_id = p.id"
                + " AND pr.price_from <= CURRENT_DATE AND (pr.price_to IS NULL OR pr.price_to >= CURRENT_DATE)";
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
            case RATING:
                expr = AVG_RATING_SUBQUERY;
                break;
            case TITLE:
            default:
                expr = "p.title";
                break;
        }
        return " ORDER BY " + expr + " " + dir + ", p.id ASC";
    }

    private static String buildWhereClause(final CatalogCriteria criteria, final ParamMap params) {
        final StringBuilder where = new StringBuilder(" WHERE p.status = ");
        where.append(params.add(ProductStatus.ACTIVE.name()));

        // C-01: hide products whose provider was disabled by an admin (soft-deactivation).
        // Mirrors the catalog "does not exist" semantics for moderated users.
        where.append(" AND EXISTS (SELECT 1 FROM users u WHERE u.id = p.provider_id AND u.enabled = TRUE)");

        if (!criteria.getLocationIds().isEmpty()) {
            where.append(" AND p.location_id IN (");
            where.append(criteria.getLocationIds().stream().map(params::add).collect(Collectors.joining(",")));
            where.append(")");
        }
        appendCategoryFiltersClause(where, params, criteria.getCategoryFilters());
        if (!criteria.getGenders().isEmpty()) {
            where.append(" AND p.gender IN (");
            where.append(criteria.getGenders().stream().map(g -> params.add(g.name())).collect(Collectors.joining(",")));
            where.append(")");
        }
        if (!criteria.getConditions().isEmpty()) {
            where.append(" AND p.condition IN (");
            where.append(criteria.getConditions().stream().map(c -> params.add(c.name())).collect(Collectors.joining(",")));
            where.append(")");
        }
        appendCurrencyAndPriceClause(where, params, criteria.getCurrencies(), criteria.getPriceRanges());
        if (criteria.getQuery() != null && !criteria.getQuery().isBlank()) {
            final String escaped = criteria.getQuery().trim()
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_");
            where.append(" AND LOWER(p.title) LIKE LOWER(")
                 .append(params.add("%" + escaped + "%"))
                 .append(") ESCAPE '\\'");
        }
        if (criteria.getDateFrom() != null && criteria.getDateTo() != null) {
            where.append(" AND NOT EXISTS (")
                 .append("SELECT 1 FROM blocks b")
                 .append(" WHERE b.product_id = p.id")
                 .append(" AND b.block_from <= ").append(params.add(criteria.getDateTo()))
                 .append(" AND b.block_to >= ").append(params.add(criteria.getDateFrom()))
                 .append(")");
        }
        if (criteria.getMinRating() != null) {
            where.append(" AND ").append(AVG_RATING_SUBQUERY).append(" >= ")
                 .append(params.add(criteria.getMinRating().doubleValue()));
        }
        return where.toString();
    }

    /**
     * Currency filter, optionally refined by a per-currency price range. With no ranges this is the
     * plain {@code pr.currency IN (...)} membership test. When at least one selected currency carries
     * a {@link PriceRange}, the clause becomes an OR-enumeration so each currency constrains only its
     * own products (a currency without a range stays unconstrained) — e.g.
     * {@code AND ((pr.currency = ? AND pr.amount >= ? AND pr.amount <= ?) OR (pr.currency = ?))}.
     * {@code pr} resolves to the effective-price row (ids query) / the active-price join (count query).
     */
    private static void appendCurrencyAndPriceClause(final StringBuilder where, final ParamMap params,
                                                     final List<Currency> currencies,
                                                     final Map<Currency, PriceRange> priceRanges) {
        if (currencies.isEmpty()) {
            return;
        }
        if (priceRanges.isEmpty()) {
            where.append(" AND pr.currency IN (");
            where.append(currencies.stream().map(c -> params.add(c.name())).collect(Collectors.joining(",")));
            where.append(")");
            return;
        }
        where.append(" AND (");
        boolean first = true;
        for (final Currency currency : currencies) {
            if (!first) {
                where.append(" OR ");
            }
            first = false;
            where.append("(pr.currency = ").append(params.add(currency.name()));
            final PriceRange range = priceRanges.get(currency);
            if (range != null) {
                if (range.getMin().isPresent()) {
                    where.append(" AND pr.amount >= ").append(params.add(range.getMin().get()));
                }
                if (range.getMax().isPresent()) {
                    where.append(" AND pr.amount <= ").append(params.add(range.getMax().get()));
                }
            }
            where.append(")");
        }
        where.append(")");
    }

    private static void appendCategoryFiltersClause(final StringBuilder where, final ParamMap params,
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
                where.append("p.category = ").append(params.add(category.name()));
            } else {
                where.append("(p.category = ").append(params.add(category.name()))
                     .append(" AND p.size IN (");
                where.append(sizes.stream().map(s -> params.add(s.name())).collect(Collectors.joining(",")));
                where.append("))");
            }
        }
        where.append(")");
    }

    private static final class ParamMap {
        private final Map<String, Object> map = new LinkedHashMap<>();
        private int counter = 1;

        String add(final Object value) {
            final String name = "p" + counter++;
            map.put(name, value);
            return ":" + name;
        }

        void bind(final Query query) {
            map.forEach(query::setParameter);
        }
    }
}
