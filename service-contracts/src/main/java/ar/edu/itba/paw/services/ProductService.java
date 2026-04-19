package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;

import java.util.List;
import java.util.Optional;

public interface ProductService {
    public Product createProduct(final Long providerId, final String title, final String description, final Location location, final Condition condition, final Size size, final String brand, final Gender gender, final Category category, final List<byte[]> imagelList);

    public Optional<Product> findById(final Long id);

    public Optional<Product> updateProduct(final Long id, final String title, final String description,
                                           final Location location, final Condition condition, final Size size,
                                           final String brand, final Gender gender, final Category category);

    public List<Product> findByLocation(final Location location);

    public List<Product> findByProvider(final Long providerId);

    public void validateSizeForCategory(final Size size, final Category category);

    public void addImages(final Long productId, final List<byte[]> images);

    public void updateStatus(final Long productId, final ProductStatus status);

}
