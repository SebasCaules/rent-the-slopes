package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import com.fasterxml.uuid.Generators;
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
import java.util.UUID;

@Repository
public class PriceJdbcDao implements PriceDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<Price> PRICE_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new Price(
                    rs.getObject("id", UUID.class),
                    rs.getObject("product_id", UUID.class),
                    rs.getBigDecimal("amount"),
                    rs.getObject("price_from", LocalDate.class),
                    rs.getObject("price_to", LocalDate.class)
            );

    @Autowired
    public PriceJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("prices");
    }

    @Override
    public Price createPrice(final UUID productId, final BigDecimal amount, final LocalDate priceFrom, final LocalDate priceTo) {
        final UUID id = Generators.timeBasedEpochGenerator().generate();

        final Map<String, Object> values = new HashMap<>();
        values.put("id", id);
        values.put("product_id", productId);
        values.put("amount", amount);
        values.put("price_from", priceFrom);
        values.put("price_to", priceTo);

        jdbcInsert.execute(values);

        return new Price(id, productId, amount, priceFrom, priceTo);
    }

    @Override
    public Optional<Price> findById(final UUID id) {
        return jdbcTemplate.query("SELECT * FROM prices WHERE id = ?", PRICE_ROW_MAPPER, id)
                .stream().findAny();
    }

    @Override
    public Optional<Price> getPriceAt(UUID productId, LocalDate date) {
        return jdbcTemplate.query(
                "SELECT * FROM prices WHERE product_id = ? AND price_from <= ? AND price_to >= ?",
                PRICE_ROW_MAPPER,
                productId, date, date
        ).stream().findAny();
    }
}
