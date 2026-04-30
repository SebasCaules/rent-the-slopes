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
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ProductServiceImpl implements ProductService {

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
            throw new ForbiddenException("You are not the owner of this product");
        }
        return product;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> getProductsByProvider(final Long userId) {
        final List<Product> shells = productDao.findByProvider(userId);
        if (shells.isEmpty()) return shells;
        final List<Long> ids = shells.stream().map(Product::getId).collect(Collectors.toList());
        final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids);
        return shells.stream()
                .map(shell -> {
                    final List<Price> prices = priceService.findByProductId(shell.getId());
                    final List<Image> images = imagesMap.getOrDefault(shell.getId(), Collections.emptyList());
                    return rebuild(shell, images, prices);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Product createProduct(final Long userId, final String title, final String description,
                                 final Location location, final Condition condition, final Size size,
                                 final String brand, final Gender gender, final Category category,
                                 final List<byte[]> imageBytes, final BigDecimal price, final Currency currency) {
        if (imageBytes == null || imageBytes.isEmpty()) {
            throw new IllegalArgumentException("A product requires at least one image");
        }
        final Product shell = productDao.createProduct(userId, title, description, location, condition,
                size, brand, gender, category);
        priceService.createPrice(shell.getId(), price, currency);
        productImageService.addImages(shell.getId(), imageBytes);
        return getProductById(shell.getId());
    }

    @Override
    @Transactional
    public Product updateProduct(final Long productId, final Long userId, final String title,
                                 final String description, final Location location, final Condition condition,
                                 final Size size, final String brand, final Gender gender, final Category category,
                                 final List<byte[]> imageBytes, final BigDecimal price, final Currency currency,
                                 final ProductStatus status) {
        final Product current = getOwnedProduct(productId, userId);

        productDao.updateProduct(productId, title, description, location, condition, size,
                brand, gender, category, status);

        final Price currentPrice = current.getCurrentPrice();
        final boolean priceChanged = currentPrice.getAmount().compareTo(price) != 0
                || !currentPrice.getCurrency().equals(currency);
        if (priceChanged) {
            priceService.updatePrice(productId, price, currency);
        }

        if (imageBytes != null && !imageBytes.isEmpty()) {
            productImageService.addImages(productId, imageBytes);
        }

        return getProductById(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> findByLocation(final Location location) {
        final List<Product> shells = productDao.findByLocation(location);
        if (shells.isEmpty()) return shells;
        final List<Long> ids = shells.stream().map(Product::getId).collect(Collectors.toList());
        final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids);
        return shells.stream()
                .map(shell -> {
                    final List<Price> prices = priceService.findByProductId(shell.getId());
                    final List<Image> images = imagesMap.getOrDefault(shell.getId(), Collections.emptyList());
                    return rebuild(shell, images, prices);
                })
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void updateStatus(final Long productId, final Long userId, final ProductStatus status) {
        getOwnedProduct(productId, userId);
        productDao.updateStatus(productId, status);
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
        return productDao.existsById(productId);
    }

    private static final int DEFAULT_PAGE_SIZE = 12;
    private static final int MAX_PAGE_SIZE = 100;

    @Override
    @Transactional(readOnly = true)
    public Page<Product> searchCatalog(final CatalogCriteria raw) {
        final int pageSize = normalizePageSize(raw.getPageSize());
        final int pageNumber = normalizePageNumber(raw.getPageNumber());
        final String query = normalizeQuery(raw.getQuery());

        final CatalogCriteria normalized = new CatalogCriteria(
                raw.getLocations(), raw.getCategoryFilters(),
                raw.getGenders(), raw.getConditions(),
                query, pageNumber, pageSize,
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

    private int normalizePageSize(final int pageSize) {
        if (pageSize <= 0) return DEFAULT_PAGE_SIZE;
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private int normalizePageNumber(final int pageNumber) {
        return pageNumber >= 1 ? pageNumber : 1;
    }

    private String normalizeQuery(final String query) {
        if (query == null || query.isBlank()) return null;
        return query.trim();
    }
}
