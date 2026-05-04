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
}
