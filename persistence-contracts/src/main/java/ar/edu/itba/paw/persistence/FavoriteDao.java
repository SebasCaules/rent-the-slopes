package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;

import java.util.Set;

public interface FavoriteDao { // Azu

    void addFavorite(Long userId, Long productId);

    void removeFavorite(Long userId, Long productId);

    boolean isFavorite(Long userId, Long productId);

    Set<Long> findProductIdsByUser(Long userId);

    Page<Long> findProductIdsByUser(Long userId, int pageNumber, int pageSize);
}
