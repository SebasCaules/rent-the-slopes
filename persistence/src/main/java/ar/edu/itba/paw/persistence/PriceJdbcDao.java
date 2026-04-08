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
    public Optional<Price> getPriceAt(Long productId, LocalDate date) {
        return jdbcTemplate.query(
                "SELECT * FROM prices WHERE product_id = ? AND price_from <= ? AND price_to >= ?",
                PRICE_ROW_MAPPER,
                productId, java.sql.Date.valueOf(date), java.sql.Date.valueOf(date)
        ).stream().findAny();
    }

    /*
    Dos precios NO se superponen si:
        nuevo.to < viejo.from   (está totalmente antes)
        o
        nuevo.from > viejo.to   (está totalmente después)
    Por eso, para que se superpongan, debe cumplirse que:
        nuevo.to >= viejo.from  (no está totalmente antes)
        y
        nuevo.from <= viejo.to  (no está totalmente después)
    */
    @Override
    public boolean existsOverlappingPrice(final Long productId, final LocalDate priceFrom, final LocalDate priceTo) {
        final Boolean exists = jdbcTemplate.queryForObject(
                "SELECT EXISTS( SELECT 1 FROM prices WHERE product_id = ? AND price_from <= ? AND price_to >= ? )",
                Boolean.class,
                productId, java.sql.Date.valueOf(priceTo), java.sql.Date.valueOf(priceFrom)
        );

        return Boolean.TRUE.equals(exists);
    }
}
