package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ImageDao { // Tiago
    Image createImage(final byte[] bytes);
    List<Image> createImages(final List<byte[]> bytes);
    Image createProtectedImage(final byte[] bytes);

    /**
     * Copies each existing image into a brand-new row, duplicating its bytes and {@code protected} flag
     * <strong>entirely inside the database</strong> — the BLOBs never travel into the JVM heap. Returns
     * the new image ids positionally aligned with {@code sourceImageIds} (preserving order). Used when
     * replicating a product so its (possibly several multi-MB) images are duplicated without loading any
     * source blob into memory. Empty/null input yields an empty list.
     */
    List<Long> copyImages(final List<Long> sourceImageIds);
    Optional<Image> findById(final Long id);
    void grantAccess(final Long imageId, final Long userId);
    void grantAccess(final Long imageId, final Collection<Long> userIds);
    boolean hasAccess(final Long imageId, final Long userId);
    void deleteById(final Long imageId);
    void deleteByIds(final Collection<Long> imageIds);
}
