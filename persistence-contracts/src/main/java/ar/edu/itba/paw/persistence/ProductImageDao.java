package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ProductImageDao { // Tiago

    void addImages(Long productId, List<Image> images);

    /**
     * Returns the product's image ids in display order — the product aggregate uses them only to build
     * {@code /images/{id}} URLs, so the BLOBs are never materialised. To serve the actual bytes of a
     * single image use {@link ImageDao#findById(Long)}. Empty list when the product has no images.
     */
    List<Long> getImageIdsByProductId(Long productId);

    /** Batch variant of {@link #getImageIdsByProductId(Long)}: productId → its image ids in display
     *  order, for every product in the input that has at least one image. Products without images are
     *  absent. Empty input yields an empty map. */
    Map<Long, List<Long>> findByProductIds(Collection<Long> productIds);

    void removeFromProduct(Long productId, Collection<Long> imageIds);

    void setOrder(Long productId, List<Long> orderedImageIds);
}
