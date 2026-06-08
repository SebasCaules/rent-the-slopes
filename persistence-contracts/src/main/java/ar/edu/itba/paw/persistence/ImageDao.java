package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ImageDao { // Tiago
    Image createImage(byte[] bytes);
    List<Image> createImages(List<byte[]> bytes);
    Image createProtectedImage(byte[] bytes);

    /**
     * Copies each existing image into a brand-new row, duplicating its bytes and {@code protected} flag
     * <strong>entirely inside the database</strong> — the BLOBs never travel into the JVM heap. Returns
     * the new image ids positionally aligned with {@code sourceImageIds} (preserving order). Used when
     * replicating a product so its (possibly several multi-MB) images are duplicated without loading any
     * source blob into memory. Empty/null input yields an empty list.
     */
    List<Long> copyImages(List<Long> sourceImageIds);
    Optional<Image> findById(Long id);
    void grantAccess(Long imageId, Long userId);
    void grantAccess(Long imageId, Collection<Long> userIds);
    boolean hasAccess(Long imageId, Long userId);
    void deleteById(Long imageId);
    void deleteByIds(Collection<Long> imageIds);
}
