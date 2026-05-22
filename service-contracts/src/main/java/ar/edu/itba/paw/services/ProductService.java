package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.services.dto.RentPriceResult;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;
import ar.edu.itba.paw.services.exceptions.NoPriceForRentRangeException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ProductService {

    Product getProductById(Long productId);

    /** Full detail: hydrates effectivePrice, defaultPrice, effectiveSpecialPrices and images. */
    Product getProductDetail(Long productId);

    /**
     * Returns the same product detail as {@link #getProductDetail(Long)} and additionally records a
     * view via {@link ProductViewService#recordView(Long, Long, Long)} for the given
     * {@code viewerUserId} (nullable for anonymous viewers). This is the intended entry point for
     * public detail-page rendering; other callers that just need the detail (form-error re-render,
     * owner management screens) should keep using {@link #getProductDetail(Long)}.
     */
    Product getProductDetailAndRecordView(Long productId, Long viewerUserId);

    Product getOwnedProduct(Long productId, Long userId);

    List<SpecialPriceDto> getActiveSpecialDtos(Product product);

    List<Product> findByIds(Collection<Long> ids);

    Page<Product> getProductsByProvider(Long userId, int pageNumber);

    /** Admin moderation listing — paginated across ALL products and statuses, newest first. */
    Page<Product> getAllProductsPaginated(int pageNumber);

    Product createProduct(Long userId, String title, String description,
                          Long locationId, Condition condition, Size size,
                          String brand, Gender gender, Category category,
                          List<byte[]> imageBytes, BigDecimal price, Currency currency,
                          List<SpecialPriceDto> specialPrices);

    Product updateProduct(Long productId, Long userId, String title, String description,
                          Long locationId, Condition condition, Size size,
                          String brand, Gender gender, Category category,
                          List<Long> existingImageOrder, List<byte[]> newImageBytes,
                          BigDecimal price, ProductStatus status, List<SpecialPriceDto> specialPrices);

    void activatePendingForLocation(Long locationId);

    Product updateStatus(Long productId, Long userId, ProductStatus status);

    /** Forces a product to DELETED bypassing ownership. actorUserId is logged for audit.
     *  Only callable from admin-protected endpoints. */
    Product adminForceDelete(Long actorUserId, Long productId);

    /** Forces a product to PAUSED bypassing ownership. actorUserId is logged for audit.
     *  Only callable from admin-protected endpoints. */
    Product adminForcePause(Long actorUserId, Long productId);

    /** Forces a product back to ACTIVE bypassing ownership. actorUserId is logged for audit.
     *  Only callable from admin-protected endpoints. */
    Product adminForceResume(Long actorUserId, Long productId);

    /**
     * Computes the total price and currency for a rent of this product across [from, to],
     * applying the effective-price-per-segment algorithm.
     *
     * @throws NoPriceForRentRangeException if no price row covers any part of the requested range
     */
    RentPriceResult computeRentPrice(Long productId, LocalDate from, LocalDate to);

    void validateSizeForCategory(Size size, Category category);

    boolean existsById(Long productId);

    Page<Product> searchCatalog(CatalogCriteria criteria);
}
