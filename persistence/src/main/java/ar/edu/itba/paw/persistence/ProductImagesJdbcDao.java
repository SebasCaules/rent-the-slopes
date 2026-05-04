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
import java.util.stream.Collectors;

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
        final int[] position = new int[]{(maxPos != null ? maxPos : 0) + 1};
        jdbcTemplate.batchUpdate(
                "INSERT INTO product_images (product_id, image_id, position) VALUES (?, ?, ?)",
                images,
                images.size(),
                (ps, image) -> {
                    ps.setLong(1, productId);
                    ps.setLong(2, image.getId());
                    ps.setInt(3, position[0]++);
                });
    }

    @Override
    public List<Image> findByProductId(final Long productId) {
        return jdbcTemplate.query(
                "SELECT i.id, i.bytes, pi.position FROM product_images pi JOIN images i ON i.id = pi.image_id WHERE pi.product_id = ? ORDER BY pi.position, pi.image_id",
                (rs, rowNum) -> new Image(rs.getLong("id"), rs.getBytes("bytes"), rs.getInt("position")),
                productId);
    }

    @Override
    public List<Long> getImageIdsByProductId(final Long productId) {
        return jdbcTemplate.queryForList(
                "SELECT image_id FROM product_images WHERE product_id = ? ORDER BY position, image_id",
                Long.class,
                productId);
    }

    @Override
    public void removeFromProduct(final Long productId, final Collection<Long> imageIds) {
        if (imageIds == null || imageIds.isEmpty()) return;
        final String placeholders = imageIds.stream().map(id -> "?").collect(Collectors.joining(","));
        final List<Object> params = new ArrayList<>();
        params.add(productId);
        params.addAll(imageIds);
        jdbcTemplate.update(
                "DELETE FROM product_images WHERE product_id = ? AND image_id IN (" + placeholders + ")",
                params.toArray());
    }

    @Override
    public void setOrder(final Long productId, final List<Long> orderedImageIds) {
        if (orderedImageIds == null || orderedImageIds.isEmpty()) return;
        final int[] position = new int[]{1};
        jdbcTemplate.batchUpdate(
                "UPDATE product_images SET position = ? WHERE product_id = ? AND image_id = ?",
                orderedImageIds,
                orderedImageIds.size(),
                (ps, imageId) -> {
                    ps.setInt(1, position[0]++);
                    ps.setLong(2, productId);
                    ps.setLong(3, imageId);
                });
    }

    @Override
    public Map<Long, List<Image>> findByProductIds(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        final List<Long> ids = new ArrayList<>(productIds);
        final String sql = "SELECT product_id, image_id, position FROM product_images"
                + " WHERE product_id IN (" + String.join(",", Collections.nCopies(ids.size(), "?")) + ")"
                + " ORDER BY product_id, position, image_id";
        final Map<Long, List<Image>> result = new LinkedHashMap<>();
        jdbcTemplate.query(sql, (rs) -> {
            final Long productId = rs.getLong("product_id");
            result.computeIfAbsent(productId, k -> new ArrayList<>())
                  .add(new Image(rs.getLong("image_id"), null, rs.getInt("position")));
        }, ids.toArray());
        return result;
    }
}
