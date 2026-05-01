package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ProductImagesJdbcDao implements ProductImageDao {

    private final JdbcTemplate jdbcTemplate;

    @Autowired
    public ProductImagesJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Override
    public void addImages(final Long productId, final List<Image> images) {
        if (images == null || images.isEmpty()) return;
        final Integer maxPos = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(position), 0) FROM product_images WHERE product_id = ?",
                Integer.class, productId);
        int position = (maxPos != null ? maxPos : 0) + 1;
        for (final Image image : images) {
            jdbcTemplate.update("INSERT INTO product_images (product_id, image_id, position) VALUES (?, ?, ?)",
                    productId, image.getId(), position);
            position++;
        }
    }

    @Override
    public List<Image> findByProductId(final Long productId) {
        return jdbcTemplate.query(
                "SELECT i.id, i.bytes, pi.position FROM product_images pi JOIN images i ON i.id = pi.image_id WHERE pi.product_id = ? ORDER BY pi.position",
                (rs, rowNum) -> new Image(rs.getLong("id"), rs.getBytes("bytes"), rs.getInt("position")),
                productId);
    }

    @Override
    public Map<Long, List<Image>> findByProductIds(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        final List<Long> ids = new ArrayList<>(productIds);
        final String sql = "SELECT product_id, image_id, position FROM product_images"
                + " WHERE product_id IN (" + String.join(",", Collections.nCopies(ids.size(), "?")) + ")"
                + " ORDER BY product_id, position";
        final Map<Long, List<Image>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, (rs) -> {
            final long productId = rs.getLong("product_id");
            result.computeIfAbsent(productId, k -> new ArrayList<>())
                  .add(new Image(rs.getLong("image_id"), null, rs.getInt("position")));
        }, ids.toArray());
        return result;
    }
}
