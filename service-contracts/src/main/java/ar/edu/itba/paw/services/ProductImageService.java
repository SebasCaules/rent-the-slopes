package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ProductImageService {

    List<Long> addImages(Long productId, List<byte[]> imageBytes);

    List<Long> syncImages(Long productId, List<Long> existingOrder, List<byte[]> newImageBytes);

    List<Image> findByProductId(Long productId);

    Map<Long, List<Image>> findByProductIds(Collection<Long> productIds);

    /** Returns productId → cover image id (the first image in the product's ordered list) for every
     *  product in the input that has at least one image. Products without images are absent from the
     *  result. Empty input yields an empty map. Used to bulk-resolve covers in admin lists without
     *  N+1 lookups. */
    Map<Long, Long> findCoverImageIdsByProductIds(Collection<Long> productIds);
}
