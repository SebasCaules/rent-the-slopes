package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductDao { // Azu

    Product createProduct(Long providerId, String title, String description,
                          Long locationId, Condition condition, Size size,
                          String brand, Gender gender, Category category,
                          ProductStatus status);

    Optional<Product> findById(Long productId);

    List<Product> findByProvider(Long providerId);

    Page<Product> findByProvider(Long providerId, int pageNumber, int pageSize);

    /** Admin moderation listing — paginated across ALL products and statuses, newest first. */
    Page<Product> findAllPaginated(int pageNumber, int pageSize);

    Optional<Product> updateProduct(Long productId, String title, String description,
                                    Long locationId, Condition condition, Size size,
                                    String brand, Gender gender, Category category,
                                    ProductStatus status);

    void updateStatus(Long productId, ProductStatus status);

    void updateStatusForLocation(Long locationId, ProductStatus fromStatus, ProductStatus toStatus);

    boolean existsById(Long productId);

    List<Product> findByIds(Collection<Long> productIds);

    Page<Product> findByCriteria(CatalogCriteria criteria);
}
