package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Size;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProductService {
    public Product createProduct(final String email, final String name, final String surname, final String username, final String title, final String description, final String location, final Condition condition, final Size size, final String brand, final Gender gender, final Category category, final List<byte[]> imagelList);

    public Optional<Product> findById(final UUID id);

    public Optional<Product> updateProduct(final UUID id, final String title, final String description,
                                           final String location, final Condition condition, final Size size,
                                           final String brand, final Gender gender, final Category category);

}
