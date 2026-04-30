package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class PriceJdbcDao implements PriceDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert pricesInsert;

    private static final RowMapper<Price> PRICE_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new Price(
                    rs.getLong("id"),
                    rs.getLong("product_id"),
                    rs.getBigDecimal("amount"),
                    Currency.valueOf(rs.getString("currency")),
                    rs.getDate("price_from").toLocalDate(),
                    rs.getDate("price_to").toLocalDate()
            );

    @Autowired
    public PriceJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.pricesInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("prices")
                .usingGeneratedKeyColumns("id");
    }

    @Override
    public Price createPrice(final Long productId, final BigDecimal amount, final Currency currency) {
        final LocalDate today = LocalDate.now();
        final LocalDate endOfTime = LocalDate.of(9999, 12, 31);
        final Map<String, Object> values = new HashMap<>();
        values.put("product_id", productId);
        values.put("amount", amount);
        values.put("currency", currency.name());
        values.put("price_from", java.sql.Date.valueOf(today));
        values.put("price_to", java.sql.Date.valueOf(endOfTime));
        final Number priceId = pricesInsert.executeAndReturnKey(values);
        return new Price(priceId.longValue(), productId, amount, currency, today, endOfTime);
    }

    @Override
    public void updatePrice(final Long productId, final BigDecimal amount, final Currency currency) {
        final LocalDate today = LocalDate.now();
        jdbcTemplate.update(
                "UPDATE prices SET price_to = ? WHERE product_id = ? AND price_from <= ? AND price_to >= ?",
                java.sql.Date.valueOf(today), productId,
                java.sql.Date.valueOf(today), java.sql.Date.valueOf(today));
        final Map<String, Object> values = new HashMap<>();
        values.put("product_id", productId);
        values.put("amount", amount);
        values.put("currency", currency.name());
        values.put("price_from", java.sql.Date.valueOf(today));
        values.put("price_to", java.sql.Date.valueOf(LocalDate.of(9999, 12, 31)));
        pricesInsert.execute(values);
    }

    @Override
    public List<Price> findByProductId(final Long productId) {
        return jdbcTemplate.query(
                "SELECT * FROM prices WHERE product_id = ? ORDER BY price_from ASC",
                PRICE_ROW_MAPPER, productId);
    }

    @Override
    public Optional<Price> findCurrentByProductId(final Long productId) {
        return jdbcTemplate.query(
                "SELECT * FROM prices WHERE product_id = ? AND price_from <= CURRENT_DATE AND price_to > CURRENT_DATE",
                PRICE_ROW_MAPPER, productId).stream().findFirst();
    }

    @Override
    public List<Price> findCurrentByProductIds(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }
        final List<Long> ids = new ArrayList<>(productIds);
        final String sql = "SELECT * FROM prices WHERE product_id IN ("
                + String.join(",", Collections.nCopies(ids.size(), "?"))
                + ") AND price_from <= CURRENT_DATE AND price_to > CURRENT_DATE";
        return jdbcTemplate.query(sql, PRICE_ROW_MAPPER, ids.toArray());
    }
}
