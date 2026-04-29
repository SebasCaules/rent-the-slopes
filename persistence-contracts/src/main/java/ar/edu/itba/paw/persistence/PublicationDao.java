package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Image;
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
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PublicationDao {

    Publication createPublication(Long providerId, String title, String description,
                                  Location location, Condition condition, Size size,
                                  String brand, Gender gender, Category category,
                                  List<Image> images, BigDecimal amount, Currency currency);

    Optional<Publication> findByProductId(Long productId);

    List<Publication> findByProvider(Long providerId);

    List<Publication> findByLocation(Location location);

    Optional<Publication> updateProduct(Long productId, String title, String description,
                                            Location location, Condition condition, Size size,
                                            String brand, Gender gender, Category category,
                                            ProductStatus status);

    void updatePrice(Long productId, BigDecimal amount, Currency currency);

    void addImages(Long productId, List<Image> images);

    void updateStatus(Long productId, ProductStatus status);

    boolean existsById(Long productId);

    List<Publication> findByIds(Collection<Long> productIds);

    Page<Publication> findByCriteria(CatalogCriteria criteria);
}
