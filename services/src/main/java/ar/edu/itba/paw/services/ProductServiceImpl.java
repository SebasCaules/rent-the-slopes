package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.CategoryGroup;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.exception.InvalidSizeForCategoryException;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class ProductServiceImpl implements ProductService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProductServiceImpl.class);

    private final ProductDao productDao;
    private final PriceService priceService;
    private final ProductImageService productImageService;

    @Autowired
    public ProductServiceImpl(final ProductDao productDao, final PriceService priceService,
                              final ProductImageService productImageService) {
        this.productDao = productDao;
        this.priceService = priceService;
        this.productImageService = productImageService;
    }

    @Override
    @Transactional(readOnly = true)
    public Product getProductById(final long productId) {
        final Product shell = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        return assemble(shell);
    }

    @Override
    @Transactional(readOnly = true)
    public Product getOwnedProduct(final long productId, final Long userId) {
        final Product product = getProductById(productId);
        if (!product.getProviderId().equals(userId)) {
            LOGGER.warn("Ownership violation on product id={} actorUserId={} ownerId={}",
                    productId, userId, product.getProviderId());
            throw new ForbiddenException("You are not the owner of this product");
        }
        return product;
    }

    private static final int MY_LISTINGS_PAGE_SIZE = 12;

    @Override
    @Transactional(readOnly = true)
    public Page<Product> getProductsByProvider(final Long userId, final int pageNumber) {
        final int page = pageNumber >= 1 ? pageNumber : 1;
        final Page<Product> partialPage = productDao.findByProvider(userId, page, MY_LISTINGS_PAGE_SIZE);
        if (partialPage.getContent().isEmpty()) {
            return partialPage;
        }
        final List<Long> ids = partialPage.getContent().stream().map(Product::getId).collect(Collectors.toList());
        final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids);
        final List<Product> products = partialPage.getContent().stream()
                .map(p -> rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()), p.getPrices()))
                .collect(Collectors.toList());
        return new Page<>(products, partialPage.getPageNumber(), partialPage.getPageSize(), partialPage.getTotalCount());
    }

    @Override
    @Transactional
    public Product createProduct(final Long userId, final String title, final String description,
                                 final Location location, final Condition condition, final Size size,
                                 final String brand, final Gender gender, final Category category,
                                 final List<byte[]> imageBytes, final BigDecimal price, final Currency currency,
                                 final List<SpecialPriceDto> specialPrices) {
        if (imageBytes == null || imageBytes.isEmpty()) {
            LOGGER.warn("Product creation rejected providerId={}: no images", userId);
            throw new IllegalArgumentException("A product requires at least one image");
        }
        final Product shell = productDao.createProduct(userId, title, description, location, condition,
                size, brand, gender, category);
        final LocalDate endOfTime = LocalDate.of(9999, 12, 31);
        priceService.createPrice(shell.getId(), price, currency, LocalDate.now(), endOfTime, false);
        if (specialPrices != null) {
            for (final SpecialPriceDto sp : specialPrices) {
                priceService.createPrice(shell.getId(), sp.getAmount(), currency, sp.getPriceFrom(), sp.getPriceTo(), true);
            }
        }
        productImageService.addImages(shell.getId(), imageBytes);
        LOGGER.info("Product created id={} providerId={} category={} location={} images={}",
                shell.getId(), userId, category, location, imageBytes.size());
        return getProductById(shell.getId());
    }

    @Override
    @Transactional
    public Product updateProduct(final Long productId, final Long userId, final String title,
                                 final String description, final Location location, final Condition condition,
                                 final Size size, final String brand, final Gender gender, final Category category,
                                 final List<byte[]> imageBytes, final BigDecimal price, final Currency currency,
                                 final ProductStatus status, final List<SpecialPriceDto> specialPrices) {
        getOwnedProduct(productId, userId);

        productDao.updateProduct(productId, title, description, location, condition, size,
                brand, gender, category, status);

        final LocalDate endOfTime = LocalDate.of(9999, 12, 31);
        final List<Price> allCurrent = priceService.findAllCurrentPrices(productId);

        final Price currentDefault = allCurrent.stream()
                .filter(p -> endOfTime.equals(p.getPriceTo()))
                .max(java.util.Comparator.comparing(Price::getInsertedAt))
                .orElse(null);
        final List<Price> currentSpecials = allCurrent.stream()
                .filter(p -> !endOfTime.equals(p.getPriceTo()))
                .collect(Collectors.toList());

        final boolean priceChanged = currentDefault == null || currentDefault.getAmount().compareTo(price) != 0;
        if (priceChanged) {
            priceService.createPrice(productId, price, currency, LocalDate.now(), endOfTime, false);
        }

        final List<SpecialPriceDto> submitted = specialPrices != null ? specialPrices : Collections.emptyList();

        for (final SpecialPriceDto sp : submitted) {
            final Price existing = currentSpecials.stream()
                    .filter(p -> p.getPriceFrom().equals(sp.getPriceFrom()) && p.getPriceTo().equals(sp.getPriceTo()))
                    .findFirst().orElse(null);
            if (existing == null || existing.getAmount().compareTo(sp.getAmount()) != 0) {
                priceService.createPrice(productId, sp.getAmount(), currency, sp.getPriceFrom(), sp.getPriceTo(), true);
            }
        }

        for (final Price old : currentSpecials) {
            final boolean stillPresent = submitted.stream()
                    .anyMatch(sp -> sp.getPriceFrom().equals(old.getPriceFrom()) && sp.getPriceTo().equals(old.getPriceTo()));
            if (!stillPresent) {
                // Restore default rate for this slot; is_special=true so it supersedes the old special row
                priceService.createPrice(productId, price, currency, old.getPriceFrom(), old.getPriceTo(), true);
            }
        }

        if (imageBytes != null && !imageBytes.isEmpty()) {
            productImageService.addImages(productId, imageBytes);
        }

        LOGGER.info("Product updated id={} providerId={} status={} priceChanged={} imagesAdded={}",
                productId, userId, status, priceChanged,
                imageBytes != null ? imageBytes.size() : 0);
        return getProductById(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> findByLocation(final Location location) {
        final List<Product> partials = productDao.findByLocation(location);
        if (partials.isEmpty()) return partials;
        final List<Long> ids = partials.stream().map(Product::getId).collect(Collectors.toList());
        final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids);
        return partials.stream()
                .map(p -> rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()), p.getPrices()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void updateStatus(final Long productId, final Long userId, final ProductStatus status) {
        getOwnedProduct(productId, userId);
        productDao.updateStatus(productId, status);
        LOGGER.info("Product status updated id={} providerId={} status={}", productId, userId, status);
    }

    @Override
    public void validateSizeForCategory(final Size size, final Category category) {
        final CategoryGroup group = category.getCategoryGroup();

        if (group == CategoryGroup.ACCESSORIES || group == CategoryGroup.EQUIPMENT) {
            if (size != null) {
                LOGGER.warn("Size validation failed: size={} not allowed for category={}", size, category);
                throw new InvalidSizeForCategoryException("{validation.publishProductForm.size.notAllowedForCategory}");
            }
            return;
        }

        if (group == CategoryGroup.CLOTHING || group == CategoryGroup.FOOTWEAR) {
            if (size == null) {
                LOGGER.warn("Size validation failed: size required for category={}", category);
                throw new InvalidSizeForCategoryException("{validation.publishProductForm.size.required}");
            }
            if (!size.isValidForCategory(category)) {
                LOGGER.warn("Size validation failed: size={} invalid for category={}", size, category);
                throw new InvalidSizeForCategoryException("{validation.publishProductForm.size.invalidForCategory}");
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsById(final Long productId) {
        return productDao.existsById(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Product> searchCatalog(final CatalogCriteria raw) {
        final int pageNumber = normalizePageNumber(raw.getPageNumber());
        final String query = normalizeQuery(raw.getQuery());

        final CatalogCriteria normalized = new CatalogCriteria(
                raw.getLocations(), raw.getCategoryFilters(),
                raw.getGenders(), raw.getConditions(), raw.getCurrencies(),
                query, pageNumber,
                raw.getOrderBy(), raw.getDirection()
        );

        final Page<Product> partialPage = productDao.findByCriteria(normalized);
        if (partialPage.getContent().isEmpty()) {
            return partialPage;
        }

        final List<Long> ids = partialPage.getContent().stream()
                .map(Product::getId).collect(Collectors.toList());
        final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids);

        final List<Product> products = partialPage.getContent().stream()
                .map(p -> rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()), p.getPrices()))
                .collect(Collectors.toList());

        return new Page<>(products, partialPage.getPageNumber(), partialPage.getPageSize(),
                partialPage.getTotalCount());
    }

    private Product assemble(final Product shell) {
        final List<Price> prices = priceService.findByProductId(shell.getId());
        final List<Image> images = productImageService.findByProductId(shell.getId());
        return rebuild(shell, images, prices);
    }

    private static Product rebuild(final Product shell, final List<Image> images, final List<Price> prices) {
        return new Product(shell.getId(), shell.getProviderId(), shell.getTitle(),
                shell.getDescription(), shell.getLocation(), shell.getCondition(),
                shell.getSize(), shell.getBrand(), shell.getGender(), shell.getCategory(),
                shell.getStatus(), images, prices);
    }

    private int normalizePageNumber(final int pageNumber) {
        return pageNumber >= 1 ? pageNumber : 1;
    }

    private String normalizeQuery(final String query) {
        if (query == null || query.isBlank()) return null;
        return query.trim();
    }
}
