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
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int DESCRIPTION_MAX_LENGTH = 1000;
    private static final int BRAND_MAX_LENGTH = 80;

    private final ProductDao productDao;

    @Autowired
    public ProductServiceImpl(final ProductDao productDao) {
        this.productDao = productDao;
    }

    @Override
    public Product createProduct(final Long providerId, final String title, final String description, final Location location, final Condition condition, final Size size, final String brand, final Gender gender, final Category category, final List<byte[]> imagesList) {
        validateId(providerId, "providerId");
        validateProductFields(title, description, location, condition, brand, gender, category);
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
        validateProductFields(title, description, location, condition, brand, gender, category);
        validateSizeForCategory(size, category);
        return productDao.updateProduct(id,title, description, location, condition, size, brand, gender, category);
    }

    @Override
    public List<Product> findByLocation(final Location location) {
        validateRequired(location, "location");
        return productDao.findByLocation(location);
    }

    @Override
    public List<Product> findByProvider(final Long providerId) {
        validateId(providerId, "providerId");
        return productDao.findByProvider(providerId);
    }

    private void validateId(final Long id, final String fieldName) {
        if (id == null || id <= 0) {
            throw new InvalidProductException(fieldName + " must be a positive number");
        }
    }

    private void validateSizeForCategory(final Size size, final Category category) {
        validateRequired(category, "category");
        final CategoryGroup group = category.getCategoryGroup();

        if (group == CategoryGroup.ACCESSORIES || group == CategoryGroup.EQUIPMENT) {
            if (size != null) {
                throw new InvalidProductException("This category must not have a size. Received category=" + category + ", size=" + size);
            }
            return;
        }

        if (group == CategoryGroup.CLOTHING || group == CategoryGroup.FOOTWEAR) {
            if (size == null) {
                throw new InvalidProductException("This category requires a size. Received category=" + category + ", size=" + size);
            }

            if (!size.isValidFor(category)) {
                throw new InvalidProductException("Invalid size for category. Received category=" + category + ", size=" + size);
            }
        }
    }

    private void validateProductFields(final String title, final String description, final Location location,
                                       final Condition condition, final String brand, final Gender gender,
                                       final Category category) {
        validateRequiredText(title, "title", TITLE_MAX_LENGTH);
        validateRequiredText(description, "description", DESCRIPTION_MAX_LENGTH);
        validateOptionalText(brand, "brand", BRAND_MAX_LENGTH);

        validateRequired(location, "location");
        validateRequired(condition, "condition");
        validateRequired(gender, "gender");
        validateRequired(category, "category");
    }

    private void validateRequired(final Object value, final String fieldName) {
        if (value == null) {
            throw new InvalidProductException(fieldName + " is required");
        }
    }

    private void validateRequiredText(final String value, final String fieldName, final int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidProductException(fieldName + " is required");
        }

        if (value.length() > maxLength) {
            throw new InvalidProductException(fieldName + " exceeds max length of " + maxLength);
        }
    }

    private void validateOptionalText(final String value, final String fieldName, final int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            return;
        }

        if (value.length() > maxLength) {
            throw new InvalidProductException(fieldName + " exceeds max length of " + maxLength);
        }
    }

}
