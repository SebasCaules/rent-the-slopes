package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ProductImageDao { // Tiago

    void addImages(Long productId, List<Image> images);

    List<Image> findByProductId(Long productId);

    List<Long> getImageIdsByProductId(Long productId);

    Map<Long, List<Image>> findByProductIds(Collection<Long> productIds);

    void removeFromProduct(Long productId, Collection<Long> imageIds);

    void setOrder(Long productId, List<Long> orderedImageIds);
}
