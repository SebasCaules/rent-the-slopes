package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductView;

import java.time.LocalDateTime;
import java.util.Optional;

public interface ProductViewDao {

    Optional<ProductView> findByUserAndProduct(Long userId, Long productId);

    ProductView save(Long productId, Long userId, LocalDateTime now);

    void touch(ProductView view, LocalDateTime now);

    Page<ProductView> findByUser(Long userId, int pageNumber, int pageSize);
}
