package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.CategoryGroup;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.exception.InvalidSizeForCategoryException;
import ar.edu.itba.paw.persistence.PublicationDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class PublicationServiceImpl implements PublicationService {

    private final PublicationDao publicationDao;
    private final ImageService imageService;

    @Autowired
    public PublicationServiceImpl(final PublicationDao publicationDao, final ImageService imageService) {
        this.publicationDao = publicationDao;
        this.imageService = imageService;
    }

    @Override
    @Transactional(readOnly = true)
    public Publication getPublicationByProductId(final long productId) {
        return publicationDao.findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Publication not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Publication> findByProductId(final long productId) {
        return publicationDao.findByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public Publication getOwnedPublication(final long productId, final Long userId) {
        final Publication publication = getPublicationByProductId(productId);
        if (!publication.getProviderId().equals(userId)) {
            throw new ForbiddenException("You are not the owner of this product");
        }
        return publication;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Publication> getPublicationsByProvider(final Long userId) {
        return publicationDao.findByProvider(userId);
    }

    @Transactional
    @Override
    public Publication createPublication(final Long userId, final String title, final String description,
                                         final Location location, final Condition condition, final Size size,
                                         final String brand, final Gender gender, final Category category,
                                         final List<byte[]> imageBytes, final BigDecimal price, final Currency currency) {
        if (imageBytes == null || imageBytes.isEmpty()) {
            throw new IllegalArgumentException("A publication requires at least one image");
        }

        final List<Image> images = new ArrayList<>();
        for (final byte[] bytes : imageBytes) {
            images.add(imageService.createImage(bytes));
        }

        return publicationDao.createPublication(userId, title, description, location, condition, size,
                brand, gender, category, images, price, currency);
    }

    @Transactional
    @Override
    public Publication updateProduct(final Long productId, final Long userId, final String title, final String description,
                                         final Location location, final Condition condition, final Size size,
                                         final String brand, final Gender gender, final Category category,
                                         final List<byte[]> imageBytes, final BigDecimal price, final Currency currency,
                                         final ProductStatus status) {
        final Publication current = getOwnedPublication(productId, userId);

        publicationDao.updateProduct(productId, title, description, location, condition, size,
                brand, gender, category, status);

        final Price currentPrice = current.getCurrentPrice();
        final boolean priceChanged = currentPrice.getAmount().compareTo(price) != 0
                || !currentPrice.getCurrency().equals(currency);
        if (priceChanged) {
            publicationDao.updatePrice(productId, price, currency);
        }

        if (imageBytes != null && !imageBytes.isEmpty()) {
            final List<Image> images = new ArrayList<>();
            for (final byte[] bytes : imageBytes) {
                images.add(imageService.createImage(bytes));
            }
            publicationDao.addImages(productId, images);
        }

        return publicationDao.findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Publication not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Publication> findByLocation(final Location location) {
        return publicationDao.findByLocation(location);
    }

    @Override
    @Transactional
    public void updateStatus(final Long productId, final Long userId, final ProductStatus status) {
        getOwnedPublication(productId, userId);
        publicationDao.updateStatus(productId, status);
    }

    @Override
    public void validateSizeForCategory(final Size size, final Category category) {
        final CategoryGroup group = category.getCategoryGroup();

        if (group == CategoryGroup.ACCESSORIES || group == CategoryGroup.EQUIPMENT) {
            if (size != null) {
                throw new InvalidSizeForCategoryException("{validation.publishProductForm.size.notAllowedForCategory}");
            }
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

    @Override
    @Transactional(readOnly = true)
    public boolean existsById(final Long productId) {
        return publicationDao.existsById(productId);
    }

    private static final int DEFAULT_PAGE_SIZE = 12;
    private static final int MAX_PAGE_SIZE = 100;

    @Override
    @Transactional(readOnly = true)
    public Page<Publication> searchCatalog(final CatalogCriteria raw) {
        final int pageSize = normalizePageSize(raw.getPageSize());
        final int pageNumber = normalizePageNumber(raw.getPageNumber());
        final String query = normalizeQuery(raw.getQuery());

        final CatalogCriteria normalized = new CatalogCriteria(
                raw.getLocations(), raw.getCategoryFilters(),
                raw.getGenders(), raw.getConditions(),
                query, pageNumber, pageSize,
                raw.getOrderBy(), raw.getDirection()
        );
        return publicationDao.findByCriteria(normalized);
    }

    private int normalizePageSize(final int pageSize) {
        if (pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private int normalizePageNumber(final int pageNumber) {
        return pageNumber >= 1 ? pageNumber : 1;
    }

    private String normalizeQuery(final String query) {
        if (query == null || query.isBlank()) {
            return null;
        }
        return query.trim();
    }
}
