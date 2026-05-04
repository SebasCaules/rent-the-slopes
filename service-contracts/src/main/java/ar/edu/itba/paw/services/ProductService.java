package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public interface ProductService {

    Product getProductById(long productId); 

    Product getOwnedProduct(long productId, Long userId);

    List<Product> findByIds(Collection<Long> ids);

    Page<Product> getProductsByProvider(Long userId, int pageNumber);

    /** Admin moderation listing — paginated across ALL products and statuses, newest first. */
    Page<Product> getAllProductsPaginated(int pageNumber);

    Product createProduct(Long userId, String title, String description,
                          Location location, Condition condition, Size size,
                          String brand, Gender gender, Category category,
                          List<byte[]> imageBytes, BigDecimal price, Currency currency,
                          List<SpecialPriceDto> specialPrices);

    Product updateProduct(Long productId, Long userId, String title, String description,
                          Location location, Condition condition, Size size,
                          String brand, Gender gender, Category category,
                          List<Long> existingImageOrder, List<byte[]> newImageBytes,
                          BigDecimal price, Currency currency, ProductStatus status, List<SpecialPriceDto> specialPrices);

    Product updateStatus(Long productId, Long userId, ProductStatus status);

    /** Forces a product to DELETED bypassing ownership. actorUserId is logged for audit.
     *  Only callable from admin-protected endpoints. */
    void adminForceDelete(long actorUserId, Long productId);

    /** Forces a product to PAUSED bypassing ownership. actorUserId is logged for audit.
     *  Only callable from admin-protected endpoints. */
    void adminForcePause(long actorUserId, Long productId);

    /** Forces a product back to ACTIVE bypassing ownership. actorUserId is logged for audit.
     *  Only callable from admin-protected endpoints. */
    void adminForceResume(long actorUserId, Long productId);

    void validateSizeForCategory(Size size, Category category);

    boolean existsById(Long productId);

    Page<Product> searchCatalog(CatalogCriteria criteria);
}
