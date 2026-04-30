package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ProductImageDao {

    void addImages(Long productId, List<Image> images);

    List<Image> findByProductId(Long productId);

    Map<Long, List<Image>> findByProductIds(Collection<Long> productIds);
}
