package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.persistence.FavoriteDao;
import ar.edu.itba.paw.persistence.PublicationDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class FavoriteServiceImpl implements FavoriteService {

    private final FavoriteDao favoriteDao;
    private final PublicationDao publicationDao;

    @Autowired
    public FavoriteServiceImpl(final FavoriteDao favoriteDao, final PublicationDao publicationDao) {
        this.favoriteDao = favoriteDao;
        this.publicationDao = publicationDao;
    }

    @Transactional
    @Override
    public void addFavorite(final Long userId, final Long productId) {
        final Publication pub = publicationDao.findByProductId(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Publication not found"));
        if (pub.getProviderId().equals(userId)) {
            throw new ForbiddenException("Owners cannot add their own publications to favorites");
        }
        favoriteDao.addFavorite(userId, productId);
    }

    @Transactional
    @Override
    public void removeFavorite(final Long userId, final Long productId) {
        favoriteDao.removeFavorite(userId, productId);
    }

    @Transactional(readOnly = true)
    @Override
    public boolean isFavorite(final Long userId, final Long productId) {
        return favoriteDao.isFavorite(userId, productId);
    }

    @Transactional(readOnly = true)
    @Override
    public List<Publication> getFavorites(final Long userId) {
        final Set<Long> ids = favoriteDao.findProductIdsByUser(userId);
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }
        return publicationDao.findByIds(ids).stream()
                .sorted(Comparator.comparing(Publication::getId).reversed())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    @Override
    public Set<Long> getFavoriteProductIds(final Long userId) {
        return favoriteDao.findProductIdsByUser(userId);
    }
}
