package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.persistence.FavoriteDao;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class FavoriteServiceImpl implements FavoriteService {

    private static final Logger LOGGER = LoggerFactory.getLogger(FavoriteServiceImpl.class);

    private final FavoriteDao favoriteDao;
    private final ProductService productService;

    @Autowired
    public FavoriteServiceImpl(final FavoriteDao favoriteDao, final ProductService productService) {
        this.favoriteDao = favoriteDao;
        this.productService = productService;
    }

    @Transactional
    @Override
    public void addFavorite(final Long userId, final Long productId) {
        if (!productService.existsById(productId)) {
            throw new ResourceNotFoundException("Product not found");
        }
        favoriteDao.addFavorite(userId, productId);
        LOGGER.info("Favorite added userId={} productId={}", userId, productId);
    }

    @Transactional
    @Override
    public void removeFavorite(final Long userId, final Long productId) {
        // Lightweight existence check (status-agnostic): a bogus productId returns a coherent 404,
        // mirroring addFavorite. Paused/deleted-but-favorited products still exist, so removal of a
        // stale favorite keeps working — only a truly non-existent product is rejected.
        if (!productService.existsById(productId)) {
            throw new ResourceNotFoundException("Product not found");
        }
        favoriteDao.removeFavorite(userId, productId);
        LOGGER.info("Favorite removed userId={} productId={}", userId, productId);
    }

    @Transactional(readOnly = true)
    @Override
    public boolean isFavorite(final Long userId, final Long productId) {
        return favoriteDao.isFavorite(userId, productId);
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<Boolean> findFavoriteStatus(final Long viewerId, final Long productId) {
        final Product product = productService.getProductById(productId);
        if (viewerId == null || product.getProviderId().equals(viewerId)) {
            return Optional.empty();
        }
        return Optional.of(favoriteDao.isFavorite(viewerId, productId));
    }

    private static final int FAVORITES_PAGE_SIZE = 12;

    @Transactional(readOnly = true)
    @Override
    public Page<Product> getFavorites(final Long userId, final int pageNumber) {
        final int page = pageNumber >= 1 ? pageNumber : 1;
        Page<Long> idPage = favoriteDao.findProductIdsByUser(userId, page, FAVORITES_PAGE_SIZE);
        // H-18: upper clamp — a page past the end refetches the last page instead of returning an empty
        // page (cátedra rule: clamp, don't show an empty page N of a now-shorter list).
        final int totalPages = idPage.getTotalPages();
        if (page > totalPages && idPage.getTotalCount() > 0) {
            idPage = favoriteDao.findProductIdsByUser(userId, totalPages, FAVORITES_PAGE_SIZE);
        }
        if (idPage.getContent().isEmpty()) {
            return new Page<>(Collections.emptyList(), idPage.getPageNumber(), idPage.getPageSize(), idPage.getTotalCount());
        }
        // H-54: findByIdsOrdered preserves the id order (favourites are ordered by product_id ASC).
        final List<Product> products = productService.findByIdsOrdered(idPage.getContent());
        return new Page<>(products, idPage.getPageNumber(), idPage.getPageSize(), idPage.getTotalCount());
    }

    @Transactional(readOnly = true)
    @Override
    public Set<Long> getFavoriteProductIds(final Long userId) {
        return favoriteDao.findProductIdsByUser(userId);
    }
}
