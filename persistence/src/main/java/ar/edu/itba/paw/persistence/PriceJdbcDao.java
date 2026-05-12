//package ar.edu.itba.paw.persistence;
//
//import ar.edu.itba.paw.models.Price;
//import ar.edu.itba.paw.models.enums.Currency;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.jdbc.core.RowMapper;
//import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
//import org.springframework.stereotype.Repository;
//
//import javax.sql.DataSource;
//import java.math.BigDecimal;
//import java.sql.ResultSet;
//import java.sql.Timestamp;
//import java.time.LocalDate;
//import java.util.ArrayList;
//import java.util.Collection;
//import java.util.Collections;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.Optional;
//
//public class PriceJdbcDao implements PriceDao {
//
//    private final JdbcTemplate jdbcTemplate;
//    private final SimpleJdbcInsert pricesInsert;
//
//    static final RowMapper<Price> PRICE_ROW_MAPPER = (ResultSet rs, int rowNum) -> {
//        final Timestamp insertedAtTs = rs.getTimestamp("inserted_at");
//        final java.sql.Date priceToSql = rs.getDate("price_to");
//        return new Price(
//                rs.getLong("id"),
//                rs.getLong("product_id"),
//                rs.getBigDecimal("amount"),
//                Currency.valueOf(rs.getString("currency")),
//                rs.getDate("price_from").toLocalDate(),
//                priceToSql != null ? priceToSql.toLocalDate() : null,
//                insertedAtTs != null ? insertedAtTs.toInstant() : null
//        );
//    };
//
//    @Autowired
//    public PriceJdbcDao(final DataSource dataSource) {
//        this.jdbcTemplate = new JdbcTemplate(dataSource);
//        this.pricesInsert = new SimpleJdbcInsert(dataSource)
//                .withTableName("prices")
//                .usingColumns("product_id", "amount", "currency", "price_from", "price_to")
//                .usingGeneratedKeyColumns("id");
//    }
//
//    @Override
//    public Price createPrice(final Long productId, final BigDecimal amount, final Currency currency,
//                             final LocalDate priceFrom, final LocalDate priceTo) {
//        final Map<String, Object> values = new HashMap<>();
//        values.put("product_id", productId);
//        values.put("amount", amount);
//        values.put("currency", currency.name());
//        values.put("price_from", java.sql.Date.valueOf(priceFrom));
//        values.put("price_to", priceTo != null ? java.sql.Date.valueOf(priceTo) : null);
//        final Long priceId = pricesInsert.executeAndReturnKey(values).longValue();
//        return jdbcTemplate.queryForObject(
//                "SELECT * FROM prices WHERE id = ?", PRICE_ROW_MAPPER, priceId);
//    }
//
//    @Override
//    public List<Price> findByProductId(final Long productId) {
//        return jdbcTemplate.query(
//                "SELECT * FROM prices WHERE product_id = ? ORDER BY price_from ASC",
//                PRICE_ROW_MAPPER, productId);
//    }
//
//    @Override
//    public Optional<Price> findCurrentByProductId(final Long productId) {
//        return jdbcTemplate.query(
//                "SELECT * FROM prices WHERE product_id = ? " +
//                "AND price_from <= CURRENT_DATE " +
//                "AND (price_to IS NULL OR price_to >= CURRENT_DATE) " +
//                "ORDER BY CASE WHEN price_to IS NOT NULL THEN 1 ELSE 0 END DESC, inserted_at DESC LIMIT 1",
//                PRICE_ROW_MAPPER, productId).stream().findFirst();
//    }
//
//    @Override
//    public List<Price> findCurrentByProductIds(final Collection<Long> productIds) {
//        if (productIds == null || productIds.isEmpty()) {
//            return Collections.emptyList();
//        }
//        final List<Long> ids = new ArrayList<>(productIds);
//        final String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
//        final String sql =
//                "SELECT p.* FROM prices p " +
//                "WHERE p.product_id IN (" + placeholders + ") " +
//                "AND p.price_from <= CURRENT_DATE " +
//                "AND (p.price_to IS NULL OR p.price_to >= CURRENT_DATE) " +
//                "AND p.id = (" +
//                "  SELECT id FROM prices" +
//                "  WHERE product_id = p.product_id" +
//                "  AND price_from <= CURRENT_DATE" +
//                "  AND (price_to IS NULL OR price_to >= CURRENT_DATE)" +
//                "  ORDER BY CASE WHEN price_to IS NOT NULL THEN 1 ELSE 0 END DESC, inserted_at DESC LIMIT 1" +
//                ")";
//        return jdbcTemplate.query(sql, PRICE_ROW_MAPPER, ids.toArray());
//    }
//
//    @Override
//    public List<Price> findAllCurrentPrices(final Long productId) {
//        return jdbcTemplate.query(
//                "SELECT * FROM prices WHERE product_id = ? " +
//                "AND (price_to IS NULL OR price_to >= CURRENT_DATE) " +
//                "ORDER BY price_from ASC",
//                PRICE_ROW_MAPPER, productId);
//    }
//
//    @Override
//    public List<Price> findOverlappingPrices(final Long productId, final LocalDate startDate,
//                                             final LocalDate endDate) {
//        return jdbcTemplate.query(
//                "SELECT * FROM prices WHERE product_id = ? " +
//                "AND price_from <= ? " +
//                "AND (price_to IS NULL OR price_to >= ?) " +
//                "ORDER BY inserted_at ASC",
//                PRICE_ROW_MAPPER,
//                productId,
//                java.sql.Date.valueOf(endDate),
//                java.sql.Date.valueOf(startDate));
//    }
//
//    @Override
//    public Optional<Price> findEffectiveDefaultPrice(final Long productId) {
//        return jdbcTemplate.query(
//                "SELECT * FROM prices WHERE product_id = ? " +
//                "AND price_to IS NULL " +
//                "ORDER BY inserted_at DESC LIMIT 1",
//                PRICE_ROW_MAPPER, productId).stream().findFirst();
//    }
//
//    @Override
//    public List<Price> findCurrentEffectiveSpecialPrices(final Long productId) {
//        return jdbcTemplate.query(
//                "SELECT p.* FROM prices p " +
//                "WHERE p.product_id = ? " +
//                "AND p.price_to IS NOT NULL " +
//                "AND p.price_to >= CURRENT_DATE " +
//                "AND p.inserted_at = (" +
//                "  SELECT MAX(p2.inserted_at) FROM prices p2 " +
//                "  WHERE p2.product_id = p.product_id " +
//                "  AND p2.price_from = p.price_from " +
//                "  AND p2.price_to = p.price_to " +
//                "  AND p2.price_to IS NOT NULL" +
//                ") " +
//                "ORDER BY p.price_from ASC",
//                PRICE_ROW_MAPPER, productId);
//    }
//}
