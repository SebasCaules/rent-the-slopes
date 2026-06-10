package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Primary
@Repository
public class ImageJpaDao implements ImageDao {

    // Placeholder payload inserted to obtain a generated id before the in-DB copy overwrites the bytes.
    private static final byte[] EMPTY_BYTES = new byte[0];

    @PersistenceContext
    private EntityManager em;

    @Override
    public Image createImage(final byte[] bytes) {
        final Image image = new Image(null, bytes);
        em.persist(image);
        return image;
    }

    @Override
    public List<Long> copyImages(final List<Long> sourceImageIds) {
        if (sourceImageIds == null || sourceImageIds.isEmpty()) {
            return Collections.emptyList();
        }
        final List<Long> newIds = new ArrayList<>(sourceImageIds.size());
        for (final Long sourceImageId : sourceImageIds) {
            newIds.add(copyImage(sourceImageId));
        }
        return newIds;
    }

    private Long copyImage(final Long sourceImageId) {
        // 1) Persist an empty placeholder so Hibernate gives us the generated id the standard JPA way
        //    (IDENTITY ⇒ the INSERT runs immediately on persist). The placeholder carries no real bytes,
        //    so nothing heavy enters the heap.
        final Image placeholder = new Image(null, EMPTY_BYTES);
        em.persist(placeholder);
        final Long newId = placeholder.getId();
        // 2) Copy the source BLOB column-to-column inside the database. The bytes never travel into the
        //    JVM — critical when replicating a product whose images can be several MB each. Scalar
        //    subqueries keep this portable across HSQLDB (tests) and PostgreSQL (prod): no RETURNING,
        //    no UPDATE...FROM, no generated-key recovery from an INSERT...SELECT.
        em.createNativeQuery(
                "UPDATE images SET " +
                "bytes = (SELECT src.bytes FROM images src WHERE src.id = :sourceId), " +
                "protected = (SELECT src.protected FROM images src WHERE src.id = :sourceId) " +
                "WHERE id = :newId")
                .setParameter("sourceId", sourceImageId)
                .setParameter("newId", newId)
                .executeUpdate();
        // 3) Detach the placeholder: its managed copy still holds the empty bytes, so leaving it in the
        //    persistence context risks a flush overwriting the bytes we just copied at the DB level.
        em.detach(placeholder);
        return newId;
    }

    @Override
    public Image createProtectedImage(final byte[] bytes) {
        final Image image = new Image(null, bytes, true);
        em.persist(image);
        return image;
    }

    @Override
    public List<Image> createImages(final List<byte[]> bytesList) {
        if (bytesList == null || bytesList.isEmpty()) {
            return Collections.emptyList();
        }
        final List<Image> images = new ArrayList<>(bytesList.size());
        for (final byte[] bytes : bytesList) {
            final Image image = new Image(null, bytes);
            em.persist(image);
            images.add(image);
        }
        return images;
    }

    @Override
    public Optional<Image> findById(final Long id) {
        return Optional.ofNullable(em.find(Image.class, id));
    }
    
    @Override
    public void grantAccess(final Long imageId, final Long userId) {
        em.createNativeQuery("INSERT INTO image_access (image_id, user_id) VALUES (:imageId, :userId)")
                .setParameter("imageId", imageId)
                .setParameter("userId", userId)
                .executeUpdate();
    }

    @Override
    public void grantAccess(final Long imageId, final Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) return;
        final List<Long> idList = new ArrayList<>(userIds);
        final StringBuilder sql = new StringBuilder("INSERT INTO image_access (image_id, user_id) VALUES ");
        for (int i = 0; i < idList.size(); i++) {
            if (i > 0) sql.append(", ");
            sql.append("(:imageId, :userId").append(i).append(")");
        }
        final Query query = em.createNativeQuery(sql.toString());
        query.setParameter("imageId", imageId);
        for (int i = 0; i < idList.size(); i++) {
            query.setParameter("userId" + i, idList.get(i));
        }
        query.executeUpdate();
    }

    @Override
    public boolean hasAccess(final Long imageId, final Long userId) {
        final Number count = (Number) em.createNativeQuery(
                        "SELECT COUNT(*) FROM image_access WHERE image_id = :imageId AND user_id = :userId")
                .setParameter("imageId", imageId)
                .setParameter("userId", userId)
                .getSingleResult();
        return count != null && count.longValue() > 0;
    }

    @Override
    public Boolean isProtected(final Long imageId) {
        // Selects only the boolean column, never the BLOB, so the web-layer access decision can run
        // without materialising the image bytes. Empty result (unknown image) maps to null.
        final List<Boolean> rows = em.createQuery(
                        "SELECT i.isProtected FROM Image i WHERE i.id = :id", Boolean.class)
                .setParameter("id", imageId)
                .getResultList();
        return rows.isEmpty() ? null : rows.get(0);
    }

    @Override
    public void deleteById(final Long imageId) {
        final Image image = em.find(Image.class, imageId);
        if (image != null) {
            em.remove(image);
        }
    }

    @Override
    public void deleteByIds(final Collection<Long> imageIds) {
        if (imageIds == null || imageIds.isEmpty()) return;
        em.createQuery("DELETE FROM Image i WHERE i.id IN :ids")
                .setParameter("ids", imageIds)
                .executeUpdate();
    }
}
