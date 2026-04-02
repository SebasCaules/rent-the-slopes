package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Rent;
import com.fasterxml.uuid.Generators;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RentJdbcDao implements RentDao {

    private final static String ID_COLUMN = "id";
    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<Rent> RENT_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new Rent(
                    rs.getObject("id", UUID.class),
                    rs.getObject("product_id", UUID.class),
                    rs.getObject("block_id", UUID.class),
                    rs.getObject("renter_id", UUID.class)
            );

    @Autowired
    public RentJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("rents")
                .usingGeneratedKeyColumns(ID_COLUMN);
    }

    @Override
    public Rent createRent(final UUID productId, final UUID blockId, final UUID renterId) {

        final Map<String, Object> values = new HashMap<>();
        values.put("product_id", productId);
        values.put("block_id", blockId);
        values.put("renter_id", renterId);

        final var kh = jdbcInsert.executeAndReturnKeyHolder(values);
        final var keys =  kh.getKeys();
        if (keys == null) {
            throw new IllegalStateException("Failed to retrieve generated key for Rent");
        }
        final var id = (UUID) keys.get(ID_COLUMN);

        return new Rent(id, productId, blockId, renterId);
    }

    @Override
    public Optional<Rent> findById(final UUID id) {
        return jdbcTemplate.query("SELECT * FROM rents WHERE id = ?", RENT_ROW_MAPPER, id)
                .stream().findAny();
    }
}
