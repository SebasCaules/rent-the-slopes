package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ProductImageService {

    List<Long> addImages(Long productId, List<byte[]> imageBytes);

    /**
     * Links already-existing images (by id) to a product, appending them after any current images and
     * preserving the given order. Unlike {@link #addImages(Long, List)} it does not create image rows
     * nor touch the BLOB bytes — used when replicating a product, whose source images are copied at the
     * DB level (see {@code ImageService.copyImage}) and only need to be attached here. Returns the linked
     * ids in order. Empty input is a no-op.
     */
    List<Long> attachImageIds(Long productId, List<Long> imageIds);

    List<Long> syncImages(Long productId, List<Long> existingOrder, List<byte[]> newImageBytes);

    /**
     * Returns the product's images in display order as <strong>id-only</strong> {@link Image} objects
     * (id set, {@code bytes == null}). The product detail/aggregate uses them only to render
     * {@code /images/{id}} URLs, so no BLOB is loaded. Serving an image's bytes is {@code ImageController}'s
     * job via {@code ImageService.findViewableById} (one image at a time).
     */
    List<Image> findByProductId(Long productId);

    /**
     * Returns the product's image ids in display order WITHOUT loading the image BLOB bytes.
     * Used by the publish/edit/replicate form prefill, which only needs the ids
     * ({@code Image::getId}) to render the existing-image order — reading the blobs there is
     * pure wasted IO. Empty list when the product has no images.
     */
    List<Long> getImageIdsByProductId(Long productId);

    Map<Long, List<Image>> findByProductIds(Collection<Long> productIds);

    /** Returns productId → cover image id (the first image in the product's ordered list) for every
     *  product in the input that has at least one image. Products without images are absent from the
     *  result. Empty input yields an empty map. Used to bulk-resolve covers in admin lists without
     *  N+1 lookups. */
    Map<Long, Long> findCoverImageIdsByProductIds(Collection<Long> productIds);
}
