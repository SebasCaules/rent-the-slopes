package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;

import java.util.List;
import java.util.Optional;

public interface ProductDao {

    Product createProduct(final Long providerId, final String title, final String description,
                          final Location location, final Condition condition, final Size size,
                          final String brand, final Gender gender, final Category category,
                          final List<Image> images, final ProductStatus status);

    Optional<Product> findById(final Long id);

    List<Product> findByLocation(final Location location);

    Optional<Product> updateProduct(final Long id, final String title, final String description,
                                    final Location location, final Condition condition, final Size size,
                                    final String brand, final Gender gender, final Category category);

    List<Product> findByProvider(final Long providerId);

    void addImages(final Long productId, final List<Image> images);

    void updateStatus(final Long productId, final ProductStatus status);
}
