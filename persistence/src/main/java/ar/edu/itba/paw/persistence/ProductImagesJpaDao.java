package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
public class ProductImagesJpaDao implements ProductImageDao {

    @PersistenceContext
    private EntityManager em;

    private static String placeholders(final int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    @Override
    public void addImages(final Long productId, final List<Image> images) {
        if (images == null || images.isEmpty()) return;
        final Number maxPos = (Number) em.createNativeQuery(
                "SELECT COALESCE(MAX(position), 0) FROM product_images WHERE product_id = :productId")
                .setParameter("productId", productId)
                .getSingleResult();
        final int startPos = maxPos.intValue() + 1;

        final StringBuilder sb = new StringBuilder(
                "INSERT INTO product_images (product_id, image_id, position) VALUES ");
        for (int i = 0; i < images.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append("(?,?,?)");
        }
        final Query q = em.createNativeQuery(sb.toString());
        int paramIdx = 1;
        for (int i = 0; i < images.size(); i++) {
            q.setParameter(paramIdx++, productId);
            q.setParameter(paramIdx++, images.get(i).getId());
            q.setParameter(paramIdx++, startPos + i);
        }
        q.executeUpdate();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Image> findByProductId(final Long productId) {
        // Id-only: the product aggregate's image list is consumed only to build /images/{id} URLs in the
        // views, never to read the bytes — so we select just image_id and never materialise the BLOBs
        // (same pattern as findByProductIds / getImageIdsByProductId). Serving the actual bytes is
        // ImageController's job via ImageDao.findById (a single image at a time).
        final List<Number> raw = em.createNativeQuery(
                "SELECT image_id FROM product_images WHERE product_id = :productId ORDER BY position, image_id")
                .setParameter("productId", productId)
                .getResultList();
        return raw.stream()
                .map(imageId -> new Image(imageId.longValue(), null))
                .collect(Collectors.toList());
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Long> getImageIdsByProductId(final Long productId) {
        final List<Number> raw = em.createNativeQuery(
                "SELECT image_id FROM product_images WHERE product_id = :productId ORDER BY position, image_id")
                .setParameter("productId", productId)
                .getResultList();
        return raw.stream().map(Number::longValue).collect(Collectors.toList());
    }

    @Override
    public Map<Long, List<Image>> findByProductIds(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) return Collections.emptyMap();
        final List<Long> ids = new ArrayList<>(productIds);
        final Query query = em.createNativeQuery(
                "SELECT product_id, image_id FROM product_images " +
                "WHERE product_id IN (" + placeholders(ids.size()) + ") " +
                "ORDER BY product_id, position, image_id");
        for (int i = 0; i < ids.size(); i++) {
            query.setParameter(i + 1, ids.get(i));
        }
        @SuppressWarnings("unchecked")
        final List<Object[]> rows = query.getResultList();
        final Map<Long, List<Image>> result = new LinkedHashMap<>();
        for (final Object[] row : rows) {
            result.computeIfAbsent(((Number) row[0]).longValue(), k -> new ArrayList<>())
                    .add(new Image(((Number) row[1]).longValue(), null));
        }
        return result;
    }

    @Override
    public void removeFromProduct(final Long productId, final Collection<Long> imageIds) {
        if (imageIds == null || imageIds.isEmpty()) return;
        final List<Long> ids = new ArrayList<>(imageIds);
        final Query query = em.createNativeQuery(
                "DELETE FROM product_images WHERE product_id = ? AND image_id IN (" + placeholders(ids.size()) + ")");
        query.setParameter(1, productId);
        for (int i = 0; i < ids.size(); i++) {
            query.setParameter(i + 2, ids.get(i));
        }
        query.executeUpdate();
    }

    @Override
    public void setOrder(final Long productId, final List<Long> orderedImageIds) {
        if (orderedImageIds == null || orderedImageIds.isEmpty()) return;

        final StringBuilder sb = new StringBuilder("UPDATE product_images SET position = CASE image_id ");
        for (int i = 0; i < orderedImageIds.size(); i++) {
            sb.append("WHEN ? THEN ").append(i + 1).append(' ');
        }
        sb.append("END WHERE product_id = ? AND image_id IN (");
        sb.append(placeholders(orderedImageIds.size()));
        sb.append(')');

        final Query q = em.createNativeQuery(sb.toString());
        int paramIdx = 1;
        for (final Long id : orderedImageIds) q.setParameter(paramIdx++, id);
        q.setParameter(paramIdx++, productId);
        for (final Long id : orderedImageIds) q.setParameter(paramIdx++, id);
        q.executeUpdate();
    }
}
