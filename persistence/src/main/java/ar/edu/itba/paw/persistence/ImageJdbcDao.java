package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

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
    public List<Image> createImages(final List<byte[]> bytes) {
        return insertImages(bytes, false);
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
    public void grantAccess(final Long imageId, final Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) return;
        final List<Long> ids = new ArrayList<>(userIds);
        jdbcTemplate.batchUpdate(
                "INSERT INTO image_access (image_id, user_id) VALUES (?, ?)",
                ids,
                ids.size(),
                (ps, userId) -> {
                    ps.setLong(1, imageId);
                    ps.setLong(2, userId);
                });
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

    @Override
    public void deleteByIds(final Collection<Long> imageIds) {
        if (imageIds == null || imageIds.isEmpty()) return;
        final String placeholders = imageIds.stream().map(id -> "?").collect(Collectors.joining(","));
        jdbcTemplate.update("DELETE FROM images WHERE id IN (" + placeholders + ")", imageIds.toArray());
    }

    private Image insertImage(final byte[] bytes, final boolean isProtected) {
        final Map<String, Object> values = new HashMap<>();
        values.put("bytes", bytes);
        values.put("protected", isProtected);
        final Number id = jdbcInsert.executeAndReturnKey(values);
        return new Image(id.longValue(), bytes, null, isProtected);
    }

    private List<Image> insertImages(final List<byte[]> bytesList, final boolean isProtected) {
        if (bytesList == null || bytesList.isEmpty()) {
            return Collections.emptyList();
        }

        return jdbcTemplate.execute((org.springframework.jdbc.core.ConnectionCallback<List<Image>>) connection -> {
            try (final PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO images (bytes, protected) VALUES (?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                for (final byte[] bytes : bytesList) {
                    ps.setBytes(1, bytes);
                    ps.setBoolean(2, isProtected);
                    ps.addBatch();
                }
                ps.executeBatch();

                final List<Image> images = new ArrayList<>(bytesList.size());
                try (final ResultSet generatedKeys = ps.getGeneratedKeys()) {
                    int index = 0;
                    while (generatedKeys.next()) {
                        if (index >= bytesList.size()) {
                            throw new IllegalStateException("Received more generated image ids than inserted images");
                        }
                        images.add(new Image(generatedKeys.getLong(1), bytesList.get(index), null, isProtected));
                        index++;
                    }
                }
                if (images.size() != bytesList.size()) {
                    throw new IllegalStateException("Expected " + bytesList.size()
                            + " generated image ids but got " + images.size());
                }
                return images;
            }
        });
    }
}
