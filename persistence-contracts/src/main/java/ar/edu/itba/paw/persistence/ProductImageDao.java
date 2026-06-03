package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ProductImageDao { // Tiago

    void addImages(Long productId, List<Image> images);

    /**
     * Returns the product's images in display order as <strong>id-only</strong> {@link Image} objects
     * (id set, {@code bytes == null}) — the product aggregate uses them only to build {@code /images/{id}}
     * URLs, so the BLOBs are never materialised here. To serve the actual bytes of a single image use
     * {@link ImageDao#findById(Long)}. Empty list when the product has no images.
     */
    List<Image> findByProductId(Long productId);

    List<Long> getImageIdsByProductId(Long productId);

    Map<Long, List<Image>> findByProductIds(Collection<Long> productIds);

    void removeFromProduct(Long productId, Collection<Long> imageIds);

    void setOrder(Long productId, List<Long> orderedImageIds);
}
