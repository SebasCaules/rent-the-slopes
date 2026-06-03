package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ProductImageService {

    List<Long> addImages(Long productId, List<byte[]> imageBytes);

    List<Long> syncImages(Long productId, List<Long> existingOrder, List<byte[]> newImageBytes);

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
