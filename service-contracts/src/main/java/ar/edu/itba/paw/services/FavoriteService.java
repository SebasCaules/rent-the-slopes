package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;

import java.util.Optional;
import java.util.Set;

public interface FavoriteService {

    Product addFavorite(Long userId, Long productId);

    void removeFavorite(Long userId, Long productId);

    boolean isFavorite(Long userId, Long productId);

    Optional<Boolean> findFavoriteStatus(Long viewerId, Long productId);

    Page<Product> getFavorites(Long userId, int pageNumber);

    Set<Long> getFavoriteProductIds(Long userId);
}
