package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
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
public class ImageJdbcDao implements ImageDao {

    private final static String ID_COLUMN = "id";
    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<Image> IMAGE_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new Image(
                    rs.getObject("id", UUID.class),
                    rs.getBytes("bytes")
            );

    @Autowired
    public ImageJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("images")
                .usingGeneratedKeyColumns("id");
    }

    @Override
    public Image createImage(final byte[] bytes) {

        final Map<String, Object> values = new HashMap<>();
        values.put("bytes", bytes);

        final var kh = jdbcInsert.executeAndReturnKeyHolder(values);
        final var keys =  kh.getKeys();
        if (keys == null) {
            throw new IllegalStateException("Failed to retrieve generated key for Rent");
        }
        final var id = (UUID) keys.get(ID_COLUMN);

        return new Image(id, bytes);
    }

    @Override
    public Optional<Image> findById(final UUID id) {
        return jdbcTemplate.query("SELECT * FROM images WHERE id = ?", IMAGE_ROW_MAPPER, id)
                .stream().findAny();
    }
}
