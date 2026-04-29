package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Publication;

import java.util.List;
import java.util.Set;

public interface FavoriteService {

    void addFavorite(Long userId, Long productId);

    void removeFavorite(Long userId, Long productId);

    boolean isFavorite(Long userId, Long productId);

    List<Publication> getFavorites(Long userId);

    Set<Long> getFavoriteProductIds(Long userId);
}
