package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.persistence.FavoriteDao;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class FavoriteServiceImpl implements FavoriteService {

    private static final Logger LOGGER = LoggerFactory.getLogger(FavoriteServiceImpl.class);

    private final FavoriteDao favoriteDao;
    private final ProductDao productDao;
    private final ProductImageService productImageService;

    @Autowired
    public FavoriteServiceImpl(final FavoriteDao favoriteDao, final ProductDao productDao,
                               final ProductImageService productImageService) {
        this.favoriteDao = favoriteDao;
        this.productDao = productDao;
        this.productImageService = productImageService;
    }

    @Transactional
    @Override
    public void addFavorite(final Long userId, final Long productId) {
        final Product product = productDao.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        if (product.getProviderId().equals(userId)) {
            LOGGER.warn("Favorite rejected userId={} productId={}: owner cannot favorite own product", userId, productId);
            throw new ForbiddenException("Owners cannot add their own products to favorites");
        }
        favoriteDao.addFavorite(userId, productId);
        LOGGER.info("Favorite added userId={} productId={}", userId, productId);
    }

    @Transactional
    @Override
    public void removeFavorite(final Long userId, final Long productId) {
        favoriteDao.removeFavorite(userId, productId);
        LOGGER.info("Favorite removed userId={} productId={}", userId, productId);
    }

    @Transactional(readOnly = true)
    @Override
    public boolean isFavorite(final Long userId, final Long productId) {
        return favoriteDao.isFavorite(userId, productId);
    }

    private static final int FAVORITES_PAGE_SIZE = 12;

    @Transactional(readOnly = true)
    @Override
    public Page<Product> getFavorites(final Long userId, final int pageNumber) {
        final int page = pageNumber >= 1 ? pageNumber : 1;
        final Page<Long> idPage = favoriteDao.findProductIdsByUser(userId, page, FAVORITES_PAGE_SIZE);
        if (idPage.getContent().isEmpty()) {
            return new Page<>(Collections.emptyList(), idPage.getPageNumber(), idPage.getPageSize(), idPage.getTotalCount());
        }
        final List<Product> partials = productDao.findByIds(idPage.getContent());
        final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(idPage.getContent());
        final List<Product> products = partials.stream()
                .map(p -> new Product(p.getId(), p.getProviderId(), p.getTitle(),
                        p.getDescription(), p.getLocation(), p.getCondition(),
                        p.getSize(), p.getBrand(), p.getGender(), p.getCategory(),
                        p.getStatus(),
                        imagesMap.getOrDefault(p.getId(), Collections.emptyList()),
                        p.getPrices()))
                .collect(Collectors.toList());
        return new Page<>(products, idPage.getPageNumber(), idPage.getPageSize(), idPage.getTotalCount());
    }

    @Transactional(readOnly = true)
    @Override
    public Set<Long> getFavoriteProductIds(final Long userId) {
        return favoriteDao.findProductIdsByUser(userId);
    }
}
