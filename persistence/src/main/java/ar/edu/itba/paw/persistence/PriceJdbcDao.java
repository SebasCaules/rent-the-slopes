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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class PriceJdbcDao implements PriceDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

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
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("prices")
                .usingGeneratedKeyColumns("id");
    }

    @Override
    public Price createPrice(final Long productId, final BigDecimal amount, final Currency currency, final LocalDate priceFrom, final LocalDate priceTo) {

        final Map<String, Object> values = new HashMap<>();
        values.put("product_id", productId);
        values.put("amount", amount);
        values.put("currency", currency.name());
        values.put("price_from", java.sql.Date.valueOf(priceFrom));
        values.put("price_to", java.sql.Date.valueOf(priceTo));

        final Number id = jdbcInsert.executeAndReturnKey(values);

        return new Price(id.longValue(), productId, amount, currency, priceFrom, priceTo);
    }

    @Override
    public Optional<Price> findById(final Long id) {
        return jdbcTemplate.query("SELECT * FROM prices WHERE id = ?", PRICE_ROW_MAPPER, id)
                .stream().findAny();
    }

    @Override
    public List<Price> findAllByProductId(final Long productId) {
        return jdbcTemplate.query(
                "SELECT * FROM prices WHERE product_id = ? ORDER BY price_from ASC",
                PRICE_ROW_MAPPER, productId);
    }

    @Override
    public Optional<Price> getPriceAt(Long productId, LocalDate date) {
        return jdbcTemplate.query(
                "SELECT * FROM prices WHERE product_id = ? AND price_from <= ? AND price_to >= ? ORDER BY price_from DESC",
                PRICE_ROW_MAPPER,
                productId, java.sql.Date.valueOf(date), java.sql.Date.valueOf(date)
        ).stream().findFirst();
    }

    @Override
    public void closeCurrentPrice(final Long productId, final LocalDate closeTo) {
        jdbcTemplate.update(
                "UPDATE prices SET price_to = ? WHERE product_id = ? AND price_from <= ? AND price_to >= ?",
                java.sql.Date.valueOf(closeTo),
                productId,
                java.sql.Date.valueOf(LocalDate.now()),
                java.sql.Date.valueOf(LocalDate.now())
        );
    }
}
