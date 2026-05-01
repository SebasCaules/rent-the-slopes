package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class ImageJdbcDao implements ImageDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<Image> IMAGE_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new Image(
                    rs.getLong("id"),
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

        final Number id = jdbcInsert.executeAndReturnKey(values);

        return new Image(id.longValue(), bytes);
    }

    @Override
    public Optional<Image> findById(final Long id) {
        return jdbcTemplate.query("SELECT * FROM images WHERE id = ?", IMAGE_ROW_MAPPER, id)
                .stream().findFirst();
    }

    @Override
    public boolean isImageOfPublication(final Long imageId) {
        final Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM product_images WHERE image_id = ?",
                Integer.class, imageId);
        return count != null && count > 0;
    }

    @Override
    public Optional<long[]> findRentParticipantsByPaymentImageId(final Long imageId) {
        final List<long[]> rows = jdbcTemplate.query(
                "SELECT r.renter_id, p.provider_id " +
                "FROM rents r " +
                "JOIN products p ON p.id = r.product_id " +
                "WHERE r.payment_image_id = ?",
                (rs, i) -> new long[] { rs.getLong(1), rs.getLong(2) },
                imageId);
        if (rows.isEmpty()) return Optional.empty();
        if (rows.size() > 1) {
            throw new IllegalStateException("payment_image_id not unique: " + imageId);
        }
        return Optional.of(rows.get(0));
    }

    @Override
    public boolean isProfilePicture(final Long imageId) {
        final Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM users WHERE profile_picture_id = ?",
                Integer.class, imageId);
        return count != null && count > 0;
    }

    @Override
    public void deleteById(final Long imageId) {
        jdbcTemplate.update("DELETE FROM images WHERE id = ?", imageId);
    }
}
