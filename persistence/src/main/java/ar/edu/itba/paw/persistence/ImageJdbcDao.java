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
                .withTableName("images");
    }

    @Override
    public Image createImage(final byte[] bytes) {
        final UUID id = Generators.timeBasedEpochGenerator().generate();

        final Map<String, Object> values = new HashMap<>();
        values.put("id", id);
        values.put("bytes", bytes);

        jdbcInsert.execute(values);

        return new Image(id, bytes);
    }

    @Override
    public Optional<Image> findById(final UUID id) {
        return jdbcTemplate.query("SELECT * FROM images WHERE id = ?", IMAGE_ROW_MAPPER, id)
                .stream().findAny();
    }
}
