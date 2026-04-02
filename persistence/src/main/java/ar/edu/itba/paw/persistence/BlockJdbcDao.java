package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.fasterxml.uuid.Generators;

@Repository
public class BlockJdbcDao implements BlockDao {

    private final static String ID_COLUMN = "id";
    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<Block> BLOCK_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new Block(
                    rs.getObject("id", UUID.class),
                    rs.getObject("block_from", LocalDate.class),
                    rs.getObject("block_to", LocalDate.class),
                    rs.getObject("product_id", UUID.class)
            );

    @Autowired
    public BlockJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("blocks")
                .usingGeneratedKeyColumns("id");
    }

    @Override
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final UUID productId) {

        final Map<String, Object> values = new HashMap<>();
        values.put("block_from", blockFrom);
        values.put("block_to", blockTo);
        values.put("product_id", productId);

        final var kh = jdbcInsert.executeAndReturnKeyHolder(values);
        final var keys =  kh.getKeys();
        if (keys == null) {
            throw new IllegalStateException("Failed to retrieve generated key for Rent");
        }
        final var id = (UUID) keys.get(ID_COLUMN);
        // Hace por atrás INSERT INTO users (email, password, username) VALUES (?, ?, ?) y devuelve el id generado

        return new Block(id, blockFrom, blockTo, productId);
    }

    @Override
    public Optional<Block> findById(final UUID id) {
        return jdbcTemplate.query("SELECT * FROM blocks WHERE id = ?", BLOCK_ROW_MAPPER, id)
                .stream().findAny();
    }
}
