package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Size;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductDao {

    Product createProduct(final UUID providerId, final String title, final String description,
                          final String location, final Condition condition, final Size size,
                          final String brand, final Gender gender, final Category category, final List<byte[]> images);

    Optional<Product> findById(final UUID id);

    Optional<Product> updateProduct(final UUID id, final String title, final String description,
                                    final String location, final Condition condition, final Size size,
                                    final String brand, final Gender gender, final Category category);
}
