package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.CategoryGroup;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.persistence.ProductDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import ar.edu.itba.paw.models.exception.InvalidProductException;

import java.util.List;
import java.util.Optional;

@Service
public class ProductServiceImpl implements ProductService {
    private final ProductDao productDao;

    @Autowired
    public ProductServiceImpl(final ProductDao productDao) {
        this.productDao = productDao;
    }

    @Override
    public Product createProduct(final Long providerId, final String title, final String description, final Location location, final Condition condition, final Size size, final String brand, final Gender gender, final Category category, final List<byte[]> imagesList) {
        validateId(providerId, "providerId");
        validateSizeForCategory(size, category);
        return productDao.createProduct(providerId, title, description, location, condition, size, brand, gender, category, imagesList);
    }

    @Override
    public Optional<Product> findById(final Long id) {
        validateId(id, "id");
        return productDao.findById(id);
    }

    @Override
    public Optional<Product> updateProduct(final Long id, final String title, final String description,
                                           final Location location, final Condition condition, final Size size,
                                           final String brand, final Gender gender, final Category category) {
        validateId(id, "id");
        validateSizeForCategory(size, category);
        return productDao.updateProduct(id,title, description, location, condition, size, brand, gender, category);
    }

    @Override
    public List<Product> findByLocation(final Location location) {
        return productDao.findByLocation(location);
    }

    private void validateId(final Long id, final String fieldName) {
        if (id == null || id <= 0) {
            throw new InvalidProductException(fieldName + " must be a positive number");
        }
    }

    private void validateSizeForCategory(final Size size, final Category category) {
        final CategoryGroup group = category.getCategoryGroup();

        if (group == CategoryGroup.ACCESSORIES || group == CategoryGroup.EQUIPMENT) {
            if (size != null) {
                throw new InvalidProductException("This category must not have a size");
            }
            return;
        }

        if (group == CategoryGroup.CLOTHING || group == CategoryGroup.FOOTWEAR) {
            if (size == null) {
                throw new InvalidProductException("This category requires a size");
            }

            if (!size.isValidFor(category)) {
                throw new InvalidProductException("Invalid size for category");
            }
        }
    }

}
