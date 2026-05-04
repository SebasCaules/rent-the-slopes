package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.models.enums.Size;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import ar.edu.itba.paw.models.Page;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.time.LocalDate;

@Repository
public class RentJdbcDao implements RentDao {

    private static final String BASE_SELECT =
        "SELECT r.id AS rent_id, r.product_id AS rent_product_id, r.block_id, " +
        "r.renter_id, r.status AS rent_status, r.payment_image_id, r.price_id, r.reminder_sent, " +
        "r.total_price AS rent_total_price, r.currency AS rent_currency, " +
        "p.id AS product_id, p.provider_id, p.title, p.description, p.location, p.condition, p.size, " +
        "p.brand, p.gender, p.category, p.status AS product_status, " +
        "b.id AS b_id, b.block_from, b.block_to, b.product_id AS b_product_id, " +
        "i.id AS image_id, i.bytes AS image_bytes, pi.position AS image_position " +
        "FROM rents r " +
        "JOIN products p ON p.id = r.product_id " +
        "JOIN blocks b ON b.id = r.block_id " +
        "LEFT JOIN product_images pi ON pi.product_id = p.id " +
        "LEFT JOIN images i ON i.id = pi.image_id";

    private static final String FIND_BY_ID_QUERY      = BASE_SELECT + " WHERE r.id = ? ORDER BY r.id, pi.position";
    private static final String FIND_BY_STATUS_AND_BLOCK_FROM_QUERY =
        BASE_SELECT + " WHERE r.status = ? AND b.block_from = ? AND r.reminder_sent = ? ORDER BY r.id, pi.position";

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    @Autowired
    public RentJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("rents")
                .usingGeneratedKeyColumns("id");
    }

    @Override
    public Rent createRent(final Long productId, final Long blockId, final Long renterId,
                           final BigDecimal totalPrice, final Currency currency) {
        final Map<String, Object> values = new HashMap<>();
        values.put("product_id", productId);
        values.put("block_id", blockId);
        values.put("renter_id", renterId);
        values.put("status", RentStatus.PENDING.name());
        values.put("reminder_sent", false);
        values.put("total_price", totalPrice);
        values.put("currency", currency.name());

        final Number id = jdbcInsert.executeAndReturnKey(values);

        return new Rent(id.longValue(), productId, null, blockId, null, renterId,
                RentStatus.PENDING, null, null, false, totalPrice, currency);
    }

    @Override
    public boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate) {
        final Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rents r " +
                "JOIN blocks b ON b.id = r.block_id " +
                "WHERE r.product_id = ? " +
                "AND r.status NOT IN (?, ?) " +
                "AND b.block_from <= ? " +
                "AND b.block_to >= ?",
                Integer.class,
                productId,
                RentStatus.CANCELLED.name(),
                RentStatus.PAYMENT_CANCELLED.name(),
                java.sql.Date.valueOf(endDate),
                java.sql.Date.valueOf(startDate)
        );
        return count != null && count > 0;
    }

    @Override
    public Optional<Rent> findById(final Long id) {
        final List<Rent> rents = queryRents(FIND_BY_ID_QUERY, id);
        return rents.stream().findFirst();
    }

    @Override
    public void updateStatus(final Long rentId, final RentStatus status) {
        jdbcTemplate.update("UPDATE rents SET status = ? WHERE id = ?", status.name(), rentId);
    }

    @Override
    public void updatePaymentImageId(final Long rentId, final Long imageId) {
        jdbcTemplate.update("UPDATE rents SET payment_image_id = ? WHERE id = ?", imageId, rentId);
    }

    @Override
    public List<Rent> findRentsByStatusAndBlockFrom(final RentStatus status, final LocalDate blockFrom, final boolean reminderSent) {
        return queryRents(
                FIND_BY_STATUS_AND_BLOCK_FROM_QUERY,
                status.name(),
                java.sql.Date.valueOf(blockFrom),
                reminderSent);
    }

    @Override
    public List<Rent> findRentsByStatusesAndBlockFrom(final List<RentStatus> statuses, final LocalDate blockFrom) {
        if (statuses == null || statuses.isEmpty()) {
            return Collections.emptyList();
        }
        final StringBuilder placeholders = new StringBuilder();
        final Object[] args = new Object[statuses.size() + 1];
        for (int i = 0; i < statuses.size(); i++) {
            if (i > 0) placeholders.append(',');
            placeholders.append('?');
            args[i] = statuses.get(i).name();
        }
        args[statuses.size()] = java.sql.Date.valueOf(blockFrom);
        final String sql = BASE_SELECT
                + " WHERE r.status IN (" + placeholders + ") AND b.block_from = ? ORDER BY r.id, pi.position";
        return queryRents(sql, args);
    }

    @Override
    public void markReminderSent(final Long rentId) {
        jdbcTemplate.update("UPDATE rents SET reminder_sent = TRUE WHERE id = ?", rentId);
    }

    @Override
    public Page<Rent> getRentsAsRenter(final Long renterId, final Set<RentStatus> statusFilter,
                                       final int pageNumber, final int pageSize) {
        final String statusClause = buildStatusClause(statusFilter);
        final Object[] countParams = buildParams(statusFilter, renterId);
        final Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rents r WHERE r.renter_id = ?" + statusClause,
                Long.class, countParams);

        final Object[] pageParams = buildParams(statusFilter, renterId, pageSize, (pageNumber - 1) * pageSize);
        final List<Long> ids = jdbcTemplate.queryForList(
                "SELECT r.id FROM rents r WHERE r.renter_id = ?" + statusClause
                + " ORDER BY r.id DESC LIMIT ? OFFSET ?",
                Long.class, pageParams);

        if (ids.isEmpty()) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, total != null ? total : 0L);
        }
        final List<Rent> rents = queryRents(
                BASE_SELECT + " WHERE r.id IN (" + placeholders(ids.size()) + ") ORDER BY r.id DESC, pi.position",
                ids.toArray());
        return new Page<>(rents, pageNumber, pageSize, total != null ? total : 0L);
    }

    @Override
    public Page<Rent> getRentsAsProvider(final Long providerId, final Set<RentStatus> statusFilter,
                                         final int pageNumber, final int pageSize) {
        final String statusClause = buildStatusClause(statusFilter);
        final Object[] countParams = buildParams(statusFilter, providerId);
        final Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rents r JOIN products p ON p.id = r.product_id"
                + " WHERE p.provider_id = ?" + statusClause,
                Long.class, countParams);

        final Object[] pageParams = buildParams(statusFilter, providerId, pageSize, (pageNumber - 1) * pageSize);
        final List<Long> ids = jdbcTemplate.queryForList(
                "SELECT r.id FROM rents r JOIN products p ON p.id = r.product_id"
                + " WHERE p.provider_id = ?" + statusClause
                + " ORDER BY r.id DESC LIMIT ? OFFSET ?",
                Long.class, pageParams);

        if (ids.isEmpty()) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, total != null ? total : 0L);
        }
        final List<Rent> rents = queryRents(
                BASE_SELECT + " WHERE r.id IN (" + placeholders(ids.size()) + ") ORDER BY r.id DESC, pi.position",
                ids.toArray());
        return new Page<>(rents, pageNumber, pageSize, total != null ? total : 0L);
    }

    private static String buildStatusClause(final Set<RentStatus> statusFilter) {
        if (statusFilter == null || statusFilter.isEmpty()) return "";
        return " AND r.status IN (" + String.join(",", Collections.nCopies(statusFilter.size(), "?")) + ")";
    }

    private static Object[] buildParams(final Set<RentStatus> statusFilter, final Object userId,
                                        final Object... extra) {
        final List<Object> params = new ArrayList<>();
        params.add(userId);
        if (statusFilter != null) {
            statusFilter.forEach(s -> params.add(s.name()));
        }
        for (final Object e : extra) params.add(e);
        return params.toArray();
    }

    private static String placeholders(final int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    @Override
    public Map<RentStatus, Long> countByStatusForRenter(final Long renterId) {
        return queryStatusCounts(
                "SELECT status, COUNT(*) AS cnt FROM rents WHERE renter_id = ? GROUP BY status",
                renterId);
    }

    @Override
    public Map<RentStatus, Long> countByStatusForProvider(final Long providerId) {
        return queryStatusCounts(
                "SELECT r.status AS status, COUNT(*) AS cnt FROM rents r " +
                "JOIN products p ON p.id = r.product_id " +
                "WHERE p.provider_id = ? GROUP BY r.status",
                providerId);
    }

    private Map<RentStatus, Long> queryStatusCounts(final String sql, final Object param) {
        final Map<RentStatus, Long> counts = new HashMap<>();
        jdbcTemplate.query(sql, rs -> {
            final RentStatus status = RentStatus.valueOf(rs.getString("status"));
            counts.put(status, rs.getLong("cnt"));
        }, param);
        return counts;
    }

    // ---- Dashboard (category-aware, date-aware) ---------------------------------------------------------

    private static final class CategoryClause {
        final String sql;
        final Object[] params;
        CategoryClause(final String sql, final Object[] params) {
            this.sql = sql;
            this.params = params;
        }
    }

    private static CategoryClause buildCategoryClause(final RentDashboardCategory category, final LocalDate today) {
        final java.sql.Date todaySql = java.sql.Date.valueOf(today);
        switch (category) {
            case ACTIVE:
                return new CategoryClause(
                        " AND (r.status IN (?, ?, ?) OR (r.status = ? AND b.block_to >= ?))",
                        new Object[]{
                                RentStatus.PENDING.name(),
                                RentStatus.APPROVED.name(),
                                RentStatus.PAYMENT_PENDING.name(),
                                RentStatus.PAYMENT_ACCEPTED.name(),
                                todaySql});
            case FINISHED:
                return new CategoryClause(
                        " AND r.status = ? AND b.block_to < ?",
                        new Object[]{RentStatus.PAYMENT_ACCEPTED.name(), todaySql});
            case EXPIRED:
                return new CategoryClause(
                        " AND r.status IN (?, ?, ?)",
                        new Object[]{
                                RentStatus.EXPIRED.name(),
                                RentStatus.PAYMENT_EXPIRED.name(),
                                RentStatus.PAYMENT_ACCEPTANCE_EXPIRED.name()});
            case REJECTED:
                return new CategoryClause(
                        " AND r.status IN (?, ?, ?)",
                        new Object[]{
                                RentStatus.REJECTED.name(),
                                RentStatus.CANCELLED.name(),
                                RentStatus.PAYMENT_CANCELLED.name()});
            default:
                throw new IllegalArgumentException("Unknown dashboard category: " + category);
        }
    }

    private static Object[] concat(final Object first, final Object[] rest, final Object... tail) {
        final Object[] out = new Object[1 + rest.length + tail.length];
        out[0] = first;
        System.arraycopy(rest, 0, out, 1, rest.length);
        System.arraycopy(tail, 0, out, 1 + rest.length, tail.length);
        return out;
    }

    @Override
    public Page<Rent> findDashboardRentsAsRenter(final Long renterId, final RentDashboardCategory category,
                                                 final LocalDate today,
                                                 final int pageNumber, final int pageSize) {
        final CategoryClause clause = buildCategoryClause(category, today);

        final Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rents r JOIN blocks b ON b.id = r.block_id"
                + " WHERE r.renter_id = ?" + clause.sql,
                Long.class, concat(renterId, clause.params));

        final List<Long> ids = jdbcTemplate.queryForList(
                "SELECT r.id FROM rents r JOIN blocks b ON b.id = r.block_id"
                + " WHERE r.renter_id = ?" + clause.sql
                + " ORDER BY r.id DESC LIMIT ? OFFSET ?",
                Long.class, concat(renterId, clause.params, pageSize, (pageNumber - 1) * pageSize));

        if (ids.isEmpty()) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, total != null ? total : 0L);
        }
        final List<Rent> rents = queryRents(
                BASE_SELECT + " WHERE r.id IN (" + placeholders(ids.size()) + ") ORDER BY r.id DESC, pi.position",
                ids.toArray());
        return new Page<>(rents, pageNumber, pageSize, total != null ? total : 0L);
    }

    @Override
    public Page<Rent> findDashboardRentsAsProvider(final Long providerId, final RentDashboardCategory category,
                                                   final LocalDate today,
                                                   final int pageNumber, final int pageSize) {
        final CategoryClause clause = buildCategoryClause(category, today);

        final Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rents r"
                + " JOIN products p ON p.id = r.product_id"
                + " JOIN blocks b ON b.id = r.block_id"
                + " WHERE p.provider_id = ?" + clause.sql,
                Long.class, concat(providerId, clause.params));

        final List<Long> ids = jdbcTemplate.queryForList(
                "SELECT r.id FROM rents r"
                + " JOIN products p ON p.id = r.product_id"
                + " JOIN blocks b ON b.id = r.block_id"
                + " WHERE p.provider_id = ?" + clause.sql
                + " ORDER BY r.id DESC LIMIT ? OFFSET ?",
                Long.class, concat(providerId, clause.params, pageSize, (pageNumber - 1) * pageSize));

        if (ids.isEmpty()) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, total != null ? total : 0L);
        }
        final List<Rent> rents = queryRents(
                BASE_SELECT + " WHERE r.id IN (" + placeholders(ids.size()) + ") ORDER BY r.id DESC, pi.position",
                ids.toArray());
        return new Page<>(rents, pageNumber, pageSize, total != null ? total : 0L);
    }

    private static final String DASHBOARD_COUNTS_SELECT =
            "SELECT "
            + "  SUM(CASE WHEN r.status IN (?, ?, ?) OR (r.status = ? AND b.block_to >= ?) THEN 1 ELSE 0 END) AS active_count,"
            + "  SUM(CASE WHEN r.status = ? AND b.block_to < ? THEN 1 ELSE 0 END) AS finished_count,"
            + "  SUM(CASE WHEN r.status IN (?, ?, ?) THEN 1 ELSE 0 END) AS expired_count,"
            + "  SUM(CASE WHEN r.status IN (?, ?, ?) THEN 1 ELSE 0 END) AS rejected_count "
            + "FROM rents r JOIN blocks b ON b.id = r.block_id";

    private Map<RentDashboardCategory, Long> queryDashboardCounts(final String sql, final LocalDate today,
                                                                  final Object... whereParams) {
        final java.sql.Date todaySql = java.sql.Date.valueOf(today);
        final Object[] params = new Object[13 + whereParams.length];
        params[0]  = RentStatus.PENDING.name();
        params[1]  = RentStatus.APPROVED.name();
        params[2]  = RentStatus.PAYMENT_PENDING.name();
        params[3]  = RentStatus.PAYMENT_ACCEPTED.name();
        params[4]  = todaySql;
        params[5]  = RentStatus.PAYMENT_ACCEPTED.name();
        params[6]  = todaySql;
        params[7]  = RentStatus.EXPIRED.name();
        params[8]  = RentStatus.PAYMENT_EXPIRED.name();
        params[9]  = RentStatus.PAYMENT_ACCEPTANCE_EXPIRED.name();
        params[10] = RentStatus.REJECTED.name();
        params[11] = RentStatus.CANCELLED.name();
        params[12] = RentStatus.PAYMENT_CANCELLED.name();
        System.arraycopy(whereParams, 0, params, 13, whereParams.length);

        final Map<RentDashboardCategory, Long> result = new EnumMap<>(RentDashboardCategory.class);
        jdbcTemplate.query(sql, rs -> {
            result.put(RentDashboardCategory.ACTIVE,   rs.getLong("active_count"));
            result.put(RentDashboardCategory.FINISHED, rs.getLong("finished_count"));
            result.put(RentDashboardCategory.EXPIRED,  rs.getLong("expired_count"));
            result.put(RentDashboardCategory.REJECTED, rs.getLong("rejected_count"));
        }, params);
        return result;
    }

    @Override
    public Map<RentDashboardCategory, Long> countDashboardCategoriesForRenter(final Long renterId, final LocalDate today) {
        return queryDashboardCounts(DASHBOARD_COUNTS_SELECT + " WHERE r.renter_id = ?", today, renterId);
    }

    @Override
    public Map<RentDashboardCategory, Long> countDashboardCategoriesForProvider(final Long providerId, final LocalDate today) {
        return queryDashboardCounts(
                DASHBOARD_COUNTS_SELECT + " JOIN products p ON p.id = r.product_id WHERE p.provider_id = ?",
                today, providerId);
    }

    private List<Rent> queryRents(final String sql, final Object... params) {
        // First pass: collect raw data without building Publications (we need to batch-load prices first to avoid N+1).
        final Map<Long, List<Image>> imagesMap = new LinkedHashMap<>();
        final Map<Long, RentRow> rowMap = new LinkedHashMap<>();
        final Set<Long> productIds = new HashSet<>();

        jdbcTemplate.query(sql, (rs) -> {
            final long rentId = rs.getLong("rent_id");

            if (!rowMap.containsKey(rentId)) {
                imagesMap.put(rentId, new ArrayList<>());

                final long paymentImageIdVal = rs.getLong("payment_image_id");
                final Long paymentImageId = rs.wasNull() ? null : paymentImageIdVal;

                final long productId = rs.getLong("product_id");
                productIds.add(productId);

                final long priceIdVal = rs.getLong("price_id");
                final Long priceId = rs.wasNull() ? null : priceIdVal;

                final RentRow row = new RentRow();
                row.rentId = rentId;
                row.productId = productId;
                row.providerId = rs.getLong("provider_id");
                row.title = rs.getString("title");
                row.description = rs.getString("description");
                row.location = Location.valueOf(rs.getString("location"));
                row.condition = Condition.valueOf(rs.getString("condition"));
                row.size = mapSize(rs.getString("size"));
                row.brand = rs.getString("brand");
                row.gender = Gender.valueOf(rs.getString("gender"));
                row.category = Category.valueOf(rs.getString("category"));
                row.productStatus = ProductStatus.valueOf(rs.getString("product_status"));

                final java.sql.Date blockFrom = rs.getDate("block_from");
                final java.sql.Date blockTo = rs.getDate("block_to");
                row.block = new Block(
                    rs.getLong("b_id"),
                    blockFrom != null ? blockFrom.toLocalDate() : null,
                    blockTo != null ? blockTo.toLocalDate() : null,
                    rs.getLong("b_product_id")
                );
                row.rentProductId = rs.getLong("rent_product_id");
                row.blockId = rs.getLong("block_id");
                row.renterId = rs.getLong("renter_id");
                row.rentStatus = RentStatus.valueOf(rs.getString("rent_status"));
                row.paymentImageId = paymentImageId;
                row.priceId = priceId;
                row.reminderSent = rs.getBoolean("reminder_sent");
                row.totalPrice = rs.getBigDecimal("rent_total_price");
                final String rentCurrencyStr = rs.getString("rent_currency");
                row.currency = rentCurrencyStr != null ? Currency.valueOf(rentCurrencyStr) : null;

                rowMap.put(rentId, row);
            }

            final Object imageIdObj = rs.getObject("image_id");
            if (imageIdObj != null) {
                imagesMap.get(rentId).add(new Image(
                    ((Number) imageIdObj).longValue(),
                    rs.getBytes("image_bytes"),
                    rs.getInt("image_position")
                ));
            }
        }, params);

        // Batch-load prices for all distinct product_ids in one query.
        final Map<Long, List<Price>> pricesByProductId = queryPricesBatch(productIds);

        // Build Rent objects using the prefetched prices.
        final List<Rent> rents = new ArrayList<>(rowMap.size());
        for (final RentRow row : rowMap.values()) {
            final Product product = new Product(
                row.productId,
                row.providerId,
                row.title,
                row.description,
                row.location,
                row.condition,
                row.size,
                row.brand,
                row.gender,
                row.category,
                row.productStatus,
                imagesMap.get(row.rentId),
                pricesByProductId.getOrDefault(row.productId, Collections.emptyList())
            );

            rents.add(new Rent(
                row.rentId,
                row.rentProductId,
                product,
                row.blockId,
                row.block,
                row.renterId,
                row.rentStatus,
                row.paymentImageId,
                row.priceId,
                row.reminderSent,
                row.totalPrice,
                row.currency
            ));
        }
        return rents;
    }

    private Map<Long, List<Price>> queryPricesBatch(final Set<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        final StringBuilder placeholders = new StringBuilder();
        final Object[] args = new Object[productIds.size()];
        int i = 0;
        for (final Long id : productIds) {
            if (i > 0) placeholders.append(',');
            placeholders.append('?');
            args[i++] = id;
        }
        final String sql = "SELECT id, product_id, amount, currency, price_from, price_to, inserted_at FROM prices "
                + "WHERE product_id IN (" + placeholders + ") ORDER BY product_id, price_from ASC";

        final Map<Long, List<Price>> result = new HashMap<>();
        jdbcTemplate.query(sql, args, (rs, rowNum) -> {
            final java.sql.Timestamp insertedAtTs = rs.getTimestamp("inserted_at");
            final java.sql.Date priceToSql = rs.getDate("price_to");
            final Price price = new Price(
                rs.getLong("id"),
                rs.getLong("product_id"),
                rs.getBigDecimal("amount"),
                Currency.valueOf(rs.getString("currency")),
                rs.getDate("price_from").toLocalDate(),
                priceToSql != null ? priceToSql.toLocalDate() : null,
                insertedAtTs != null ? insertedAtTs.toInstant() : null
            );
            result.computeIfAbsent(price.getProductId(), k -> new ArrayList<>()).add(price);
            return price;
        });
        return result;
    }

    private static final class RentRow {
        long rentId;
        long rentProductId;
        long blockId;
        long renterId;
        long productId;
        long providerId;
        String title;
        String description;
        Location location;
        Condition condition;
        Size size;
        String brand;
        Gender gender;
        Category category;
        ProductStatus productStatus;
        Block block;
        RentStatus rentStatus;
        Long paymentImageId;
        Long priceId;
        boolean reminderSent;
        BigDecimal totalPrice;
        Currency currency;
    }

    private static Size mapSize(final String name) {
        return name == null ? null : Size.valueOf(name);
    }
}
