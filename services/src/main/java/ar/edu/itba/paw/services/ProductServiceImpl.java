package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.CategoryGroup;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.persistence.ProductDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import ar.edu.itba.paw.models.exception.InvalidSizeForCategoryException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class ProductServiceImpl implements ProductService {
    private static final int TITLE_MAX_LENGTH = 120;
    private static final int DESCRIPTION_MAX_LENGTH = 1000;
    private static final int BRAND_MAX_LENGTH = 80;

    private final ProductDao productDao;
    private final ImageService imageService;

    @Autowired
    public ProductServiceImpl(final ProductDao productDao, final ImageService imageService) {
        this.productDao = productDao;
        this.imageService = imageService;
    }

    @Override
    public Product createProduct(final Long providerId, final String title, final String description, final Location location, final Condition condition, final Size size, final String brand, final Gender gender, final Category category, final List<byte[]> imagesList) {
        final List<Image> images = new ArrayList<>();
        if (imagesList != null) {
            for (final byte[] bytes : imagesList) {
                images.add(imageService.createImage(bytes));
            }
        }
        return productDao.createProduct(providerId, title, description, location, condition, size, brand, gender, category, images, ProductStatus.ACTIVE);
    }

    @Override
    public Optional<Product> findById(final Long id) {
        return productDao.findById(id);
    }

    @Override
    public Optional<Product> updateProduct(final Long id, final String title, final String description,
                                           final Location location, final Condition condition, final Size size,
                                           final String brand, final Gender gender, final Category category) {
        return productDao.updateProduct(id,title, description, location, condition, size, brand, gender, category);
    }

    @Override
    public List<Product> findByLocation(final Location location) {
        return productDao.findByLocation(location);
    }

    @Override
    public List<Product> findByProvider(final Long providerId) {
        return productDao.findByProvider(providerId);
    }

    @Override
    public void addImages(final Long productId, final List<byte[]> imagesList) {
        final List<Image> images = new ArrayList<>();
        if (imagesList != null) {
            for (final byte[] bytes : imagesList) {
                images.add(imageService.createImage(bytes));
            }
        }
        productDao.addImages(productId, images);
    }

    @Override
    public void updateStatus(final Long productId, final ProductStatus status) {
        productDao.updateStatus(productId, status);
    }

    @Override
    public void validateSizeForCategory(final Size size, final Category category) {
        final CategoryGroup group = category.getCategoryGroup();

        if (group == CategoryGroup.ACCESSORIES || group == CategoryGroup.EQUIPMENT) {
            if (size != null) {
                throw new InvalidSizeForCategoryException("{validation.publishProductForm.size.notAllowedForCategory}");
            } // la excepción la handlea el ProductSizeForCategoryValidator, que se encarga de mapear el error al campo size
            return;
        }

        if (group == CategoryGroup.CLOTHING || group == CategoryGroup.FOOTWEAR) {
            if (size == null) {
                throw new InvalidSizeForCategoryException("{validation.publishProductForm.size.required}");
            }

            if (!size.isValidForCategory(category)) {
                throw new InvalidSizeForCategoryException("{validation.publishProductForm.size.invalidForCategory}");
            }
        }
    }
}
