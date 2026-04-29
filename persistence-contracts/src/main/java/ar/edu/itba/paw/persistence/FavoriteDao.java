package ar.edu.itba.paw.persistence;

import java.util.Set;

public interface FavoriteDao {

    void addFavorite(Long userId, Long productId);

    void removeFavorite(Long userId, Long productId);

    boolean isFavorite(Long userId, Long productId);

    Set<Long> findProductIdsByUser(Long userId);
}
