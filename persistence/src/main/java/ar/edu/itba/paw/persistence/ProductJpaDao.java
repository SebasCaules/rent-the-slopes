package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.AdminProductCriteria;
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
import ar.edu.itba.paw.models.enums.PaymentPreference;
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

    // --- Shared range-total CTE fragments (single source of truth of the effective-price-per-day rule
    // in SQL) used by BOTH computeRentTotals (display total for a given id set) and
    // findPagedRentTotalsByCriteria (the TOTAL_PRICE sort). The effective row per (product, day) is the
    // exact Price.EFFECTIVE_ORDER precedence: special (price_to NOT NULL) over default, then most recent
    // inserted_at, then highest id. PostgreSQL-only (generate_series + window function), so neither path
    // is covered by an HSQLDB persistence test (cátedra-granted exception).
    //
    // CTE wiring contract: the caller's WITH must define a `src(id)` CTE (the candidate products) before
    // these, in the order  src, DAYS_CTE, RANKED_CTE, TOTALS_CTE  (each references only earlier CTEs).
    // CAST(... AS date) — not the `::date` shorthand — because Hibernate's native-query parser reads the
    // second colon of `::` as a named parameter and leaves a stray ':' that PostgreSQL rejects.
    private static final String DAYS_CTE =
            "days AS ("
            + "  SELECT CAST(generate_series(CAST(:from AS date), CAST(:to AS date), INTERVAL '1 day') AS date) AS day"
            + ")";

    private static final String RANKED_CTE =
            "ranked AS ("
            + "  SELECT s.id AS product_id, pr.amount, pr.currency,"
            + "         ROW_NUMBER() OVER ("
            + "             PARTITION BY s.id, d.day"
            + "             ORDER BY CASE WHEN pr.price_to IS NOT NULL THEN 1 ELSE 0 END DESC,"
            + "                      pr.inserted_at DESC, pr.id DESC) AS rn"
            + "  FROM src s"
            + "  CROSS JOIN days d"
            + "  JOIN prices pr ON pr.product_id = s.id"
            + "      AND pr.price_from <= d.day"
            + "      AND (pr.price_to IS NULL OR pr.price_to >= d.day)"
            + ")";

    // currency is stored as the enum name() in a VARCHAR(3) column. By domain invariant a product has a
    // single currency, so MIN(currency) == the currency of every effective day.
    private static final String TOTALS_CTE =
            "totals AS ("
            + "  SELECT product_id, SUM(amount) AS total, MIN(currency) AS currency"
            + "  FROM ranked WHERE rn = 1 GROUP BY product_id"
            + ")";

    @Override
    public Product createProduct(final Long providerId, final String title, final String description,
                                 final Long locationId,
                                 final Condition condition, final Size size,
                                 final String brand,
                                 final ar.edu.itba.paw.models.enums.Gender gender,
                                 final Category category,
                                 final PaymentPreference paymentPreference,
                                 final ProductStatus status) {
        final User provider = em.getReference(User.class, providerId);
        final Location location = em.getReference(Location.class, locationId);
        final Product product = new Product(null, provider, title, description, location, condition,
                size, brand, gender, category, paymentPreference, status,
                Collections.emptyList(), null, null, Collections.emptyList());
        em.persist(product);
        return product;
    }

    @Override
    public Optional<Product> findById(final Long productId) {
        return Optional.ofNullable(em.find(Product.class, productId));
    }

    @Override
    public boolean providerOffersBankTransfer(final Long providerId) {
        if (providerId == null) {
            return false;
        }
        return !em.createQuery(
                "SELECT 1 FROM Product p WHERE p.provider.id = :pid AND p.status <> :deleted " +
                "AND p.paymentPreference IN :prefs", Integer.class)
                .setParameter("pid", providerId)
                .setParameter("deleted", ProductStatus.DELETED)
                .setParameter("prefs", java.util.List.of(PaymentPreference.BANK_TRANSFER, PaymentPreference.BOTH))
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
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
        return findByIdsOrdered(toIds(ids));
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

        return new Page<>(findByIdsOrdered(toIds(ids)), pageNumber, pageSize, total);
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

        return new Page<>(findByIdsOrdered(ids), pageNumber, pageSize, total);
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
    public Page<Product> findByCriteria(final AdminProductCriteria criteria) {
        final ParamMap params = new ParamMap();
        final StringBuilder where = new StringBuilder(" WHERE p.status != ");
        where.append(params.add(ProductStatus.DELETED.name()));

        if (criteria.getStatus() != null) {
            where.append(" AND p.status = ").append(params.add(criteria.getStatus().name()));
        }
        if (criteria.getCategory() != null) {
            where.append(" AND p.category = ").append(params.add(criteria.getCategory().name()));
        }
        final boolean hasTitleQuery = criteria.getTitleQuery() != null && !criteria.getTitleQuery().isBlank();
        if (hasTitleQuery) {
            final String escaped = "%" + escape(criteria.getTitleQuery().trim().toLowerCase()) + "%";
            where.append(" AND LOWER(p.title) LIKE ").append(params.add(escaped)).append(" ESCAPE '\\'");
        }
        final boolean hasProviderQuery = criteria.getProviderQuery() != null && !criteria.getProviderQuery().isBlank();
        final String providerJoin = hasProviderQuery ? " LEFT JOIN users u ON p.provider_id = u.id" : "";
        if (hasProviderQuery) {
            final String escaped = "%" + escape(criteria.getProviderQuery().trim().toLowerCase()) + "%";
            where.append(" AND LOWER(u.email) LIKE ").append(params.add(escaped)).append(" ESCAPE '\\'");
        }

        final String whereStr = where.toString();
        final String joinStr = EFFECTIVE_PRICE_JOIN + providerJoin;

        final Query countQuery = em.createNativeQuery(
                "SELECT COUNT(*) FROM products p" + joinStr + whereStr);
        params.bind(countQuery);
        final long total = ((Number) countQuery.getSingleResult()).longValue();

        final int pageSize = criteria.getPageSize();
        final int lastPage = total == 0L ? 1 : (int) Math.ceil((double) total / pageSize);
        final int clampedPage = Math.min(criteria.getPageNumber(), lastPage);

        final Query idsQuery = em.createNativeQuery(
                "SELECT p.id FROM products p" + joinStr + whereStr + " ORDER BY p.id DESC");
        params.bind(idsQuery);
        idsQuery.setFirstResult((clampedPage - 1) * pageSize);
        idsQuery.setMaxResults(pageSize);

        @SuppressWarnings("unchecked")
        final List<Number> rawIds = idsQuery.getResultList();

        return new Page<>(findByIdsOrdered(toIds(rawIds)), clampedPage, pageSize, total);
    }

    @Deprecated
    @Override
    public Page<Product> findAllPaginated(final int pageNumber, final int pageSize) {
        return findByCriteria(AdminProductCriteria.builder().pageNumber(pageNumber).pageSize(pageSize).build());
    }

    @Override
    public Optional<Product> updateProduct(final Long productId, final String title, final String description,
                                           final Long locationId,
                                           final Condition condition, final Size size,
                                           final String brand,
                                           final ar.edu.itba.paw.models.enums.Gender gender,
                                           final Category category,
                                           final PaymentPreference paymentPreference,
                                           final ProductStatus status) {
        final Location location = em.getReference(Location.class, locationId);
        em.createQuery(
                "UPDATE Product p SET p.title = :title, p.description = :description, " +
                "p.location = :location, p.condition = :condition, p.size = :size, " +
                "p.brand = :brand, p.gender = :gender, p.category = :category, " +
                "p.paymentPreference = :paymentPreference, p.status = :status WHERE p.id = :id")
                .setParameter("title", title)
                .setParameter("description", description)
                .setParameter("location", location)
                .setParameter("condition", condition)
                .setParameter("size", size)
                .setParameter("brand", brand)
                .setParameter("gender", gender)
                .setParameter("category", category)
                .setParameter("paymentPreference", paymentPreference)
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
    public int reactivatePickupPausedByProvider(final Long providerId) {
        if (providerId == null) {
            return 0;
        }
        return em.createQuery(
                "UPDATE Product p SET p.status = :active "
                        + "WHERE p.provider.id = :pid AND p.status = :pickupPaused")
                .setParameter("active", ProductStatus.ACTIVE)
                .setParameter("pid", providerId)
                .setParameter("pickupPaused", ProductStatus.PAUSED_NO_PICKUP_SPOT)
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
    public boolean existsByProviderNotDeleted(final Long providerId) {
        final Long count = em.createQuery(
                "SELECT COUNT(p) FROM Product p WHERE p.provider.id = :pid AND p.status != :deleted",
                Long.class)
                .setParameter("pid", providerId)
                .setParameter("deleted", ProductStatus.DELETED)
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

        // COUNT must use the SAME single-effective-price join as the ids query (EFFECTIVE_PRICE_JOIN):
        // a plain join over all effective prices yields multiple rows for a product that has a default
        // plus an active special in the same currency, so COUNT(*) would over-count (wrong totalCount /
        // lastPage / clamp). EFFECTIVE_PRICE_JOIN picks exactly one row per product, so the count's row
        // count AND its membership (filters bind to the single effective price) match the ids query.
        final Query countQuery = em.createNativeQuery(
                "SELECT COUNT(*) FROM products p" + EFFECTIVE_PRICE_JOIN + where);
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

        return new Page<>(findByIdsOrdered(ids), pageNumber, pageSize, total);
    }

    // Range total for a GIVEN id set, used to hydrate the catalog card's rentTotal when the date filter
    // is active but the sort is NOT by total (title/condition/rating). The per-(product, day) effective
    // price uses the shared DAYS/RANKED/TOTALS CTEs (Price.EFFECTIVE_ORDER precedence). For the
    // TOTAL_PRICE sort, where the total also drives the ordering, see findPagedRentTotalsByCriteria —
    // both share the same CTE fragments. PostgreSQL-only (see the fragment comment); no HSQLDB test.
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

        // src = the given id set; the shared CTEs (days/ranked/totals) sum the effective price per day.
        final String sql =
                "WITH src AS (SELECT id FROM products WHERE id IN (" + idList + ")),"
                + DAYS_CTE + ","
                + RANKED_CTE + ","
                + TOTALS_CTE
                + " SELECT product_id, total, currency FROM totals";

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

    // TOTAL_PRICE sort: orders the catalog by the range total and, in the SAME query, returns each page
    // product's total in its own currency so the caller hydrates the card without a second total query.
    // `filtered` (the criteria-matched products) feeds the shared CTEs as `src`; cross-currency ordering
    // uses the USD-normalized total (total * exchange rate), mirroring the PRICE sort. Membership and
    // totalCount match findByCriteria (same WHERE / same count join) — only the ordering differs.
    // PostgreSQL-only (generate_series + window function); no HSQLDB persistence test (cátedra exception).
    @Override
    public Page<RentTotalSummary> findPagedRentTotalsByCriteria(final CatalogCriteria criteria) {
        final ParamMap whereParams = new ParamMap();
        final String where = buildWhereClause(criteria, whereParams);

        // Same count + clamp as findByCriteria: membership is identical (TOTAL_PRICE only reorders).
        // Uses EFFECTIVE_PRICE_JOIN (one row per product) so COUNT(*) doesn't over-count a product with
        // a default + active special in the same currency — see findByCriteria's count for the rationale.
        final Query countQuery = em.createNativeQuery(
                "SELECT COUNT(*) FROM products p" + EFFECTIVE_PRICE_JOIN + where);
        whereParams.bind(countQuery);
        final long total = ((Number) countQuery.getSingleResult()).longValue();

        final int pageSize = criteria.getPageSize();
        final int lastPage = total == 0 ? 1 : (int) Math.ceil((double) total / pageSize);
        final int pageNumber = Math.min(criteria.getPageNumber(), lastPage);

        if (total == 0) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, total);
        }

        final OrderDirection direction = criteria.getDirection() != null ? criteria.getDirection() : OrderDirection.ASC;
        // src = the criteria-filtered products (EFFECTIVE_PRICE_JOIN keeps currency/price filters meaning
        // the same as every other sort); the total is summed only to drive the ORDER BY + display.
        final String sql =
                "WITH src AS (SELECT p.id FROM products p" + EFFECTIVE_PRICE_JOIN + where + "),"
                + DAYS_CTE + ","
                + RANKED_CTE + ","
                + TOTALS_CTE
                + " SELECT t.product_id, t.total, t.currency"
                + " FROM totals t"
                + " LEFT JOIN exchange_rates er ON er.from_currency = t.currency AND er.to_currency = 'USD'"
                + " ORDER BY t.total * COALESCE(er.rate, 1.0) " + direction.name() + ", t.product_id ASC";

        final Query pageQuery = em.createNativeQuery(sql);
        whereParams.bind(pageQuery);
        pageQuery.setParameter("from", criteria.getDateFrom());
        pageQuery.setParameter("to", criteria.getDateTo());
        pageQuery.setFirstResult((pageNumber - 1) * pageSize);
        pageQuery.setMaxResults(pageSize);

        @SuppressWarnings("unchecked")
        final List<Object[]> rows = pageQuery.getResultList();
        final List<RentTotalSummary> content = new ArrayList<>(rows.size());
        for (final Object[] row : rows) {
            final long productId = ((Number) row[0]).longValue();
            final BigDecimal rowTotal = (BigDecimal) row[1];
            final Currency currency = Currency.valueOf((String) row[2]);
            content.add(new RentTotalSummary(productId, rowTotal, currency));
        }
        return new Page<>(content, pageNumber, pageSize, total);
    }

    @Override
    public List<Product> findByIdsOrdered(final List<Long> ids) {
        if (ids == null || ids.isEmpty()) return Collections.emptyList();
        // 1+1 pagination: hydrate provider and location in a single JOIN FETCH so catalog
        // renderers (cards listing provider name / city) don't trigger N+1 lazy loads.
        // Returns the products in the exact order of `ids` (the caller's pre-computed ordering).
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

    private static String escape(final String raw) {
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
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
