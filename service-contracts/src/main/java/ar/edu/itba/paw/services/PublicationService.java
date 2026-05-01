package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface PublicationService {

    Publication getPublicationByProductId(long productId);

    Optional<Publication> findByProductId(long productId);

    Publication getOwnedPublication(long productId, Long userId);

    List<Publication> getPublicationsByProvider(Long userId);

    Publication createPublication(Long userId, String title, String description,
                                  Location location, Condition condition, Size size,
                                  String brand, Gender gender, Category category,
                                  List<byte[]> imageBytes, BigDecimal price, Currency currency);

    Publication updateProduct(Long productId, Long userId, String title, String description,
                                  Location location, Condition condition, Size size,
                                  String brand, Gender gender, Category category,
                                  List<byte[]> imageBytes, BigDecimal price, Currency currency,
                                  ProductStatus status);

    List<Publication> findByLocation(Location location);

    void updateStatus(Long productId, Long userId, ProductStatus status);

    void validateSizeForCategory(Size size, Category category);

    boolean existsById(Long productId);

    Page<Publication> searchCatalog(CatalogCriteria criteria);
}
