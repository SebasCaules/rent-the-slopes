package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Repository
public class ImageJdbcDao implements ImageDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<Image> IMAGE_ROW_MAPPER = (rs, rowNum) ->
            new Image(
                    rs.getLong("id"),
                    rs.getBytes("bytes"),
                    null,
                    rs.getBoolean("protected")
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
        return insertImage(bytes, false);
    }

    @Override
    public Image createProtectedImage(final byte[] bytes) {
        return insertImage(bytes, true);
    }

    @Override
    public Optional<Image> findById(final Long id) {
        return jdbcTemplate.query("SELECT * FROM images WHERE id = ?", IMAGE_ROW_MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public void grantAccess(final Long imageId, final Long userId) {
        jdbcTemplate.update(
                "INSERT INTO image_access (image_id, user_id) VALUES (?, ?)",
                imageId, userId);
    }

    @Override
    public boolean hasAccess(final Long imageId, final Long userId) {
        final Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM image_access WHERE image_id = ? AND user_id = ?",
                Integer.class, imageId, userId);
        return count != null && count > 0;
    }

    @Override
    public void deleteById(final Long imageId) {
        jdbcTemplate.update("DELETE FROM images WHERE id = ?", imageId);
    }

    private Image insertImage(final byte[] bytes, final boolean isProtected) {
        final Map<String, Object> values = new HashMap<>();
        values.put("bytes", bytes);
        values.put("protected", isProtected);
        final Number id = jdbcInsert.executeAndReturnKey(values);
        return new Image(id.longValue(), bytes, null, isProtected);
    }
}
