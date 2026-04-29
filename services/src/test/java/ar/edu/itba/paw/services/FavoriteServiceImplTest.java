package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.persistence.FavoriteDao;
import ar.edu.itba.paw.persistence.PublicationDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@ExtendWith(MockitoExtension.class)
public class FavoriteServiceImplTest {

    @Mock
    private FavoriteDao favoriteDao;

    @Mock
    private PublicationDao publicationDao;

    @InjectMocks
    private FavoriteServiceImpl favoriteService;

    private Publication buildPublication(final Long id, final Long providerId) {
        final Price price = new Price(1L, id, BigDecimal.valueOf(100), Currency.ARS,
                LocalDate.of(2020, 1, 1), LocalDate.of(9999, 12, 31));
        return new Publication(id, providerId, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                ProductStatus.ACTIVE, Collections.emptyList(), List.of(price));
    }

    @Test
    public void testAddFavoriteWhenUserIsNotProvider() {
        // 1. Arrange
        final Long userId = 1L;
        final Long productId = 10L;
        final Publication pub = buildPublication(productId, 99L);
        Mockito.when(publicationDao.findByProductId(productId)).thenReturn(Optional.of(pub));

        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() -> favoriteService.addFavorite(userId, productId));
    }

    @Test
    public void testAddFavoriteWhenUserIsProvider() {
        // 1. Arrange
        final Long userId = 1L;
        final Long productId = 10L;
        final Publication pub = buildPublication(productId, userId);
        Mockito.when(publicationDao.findByProductId(productId)).thenReturn(Optional.of(pub));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class, () -> favoriteService.addFavorite(userId, productId));
    }

    @Test
    public void testAddFavoriteWhenProductNotFound() {
        // 1. Arrange
        final Long userId = 1L;
        final Long productId = 10L;
        Mockito.when(publicationDao.findByProductId(productId)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class, () -> favoriteService.addFavorite(userId, productId));
    }

    @Test
    public void testIsFavoriteWhenFavorited() {
        // 1. Arrange
        Mockito.when(favoriteDao.isFavorite(Mockito.anyLong(), Mockito.anyLong())).thenReturn(true);

        // 2. Exercise
        final boolean result = favoriteService.isFavorite(1L, 10L);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsFavoriteWhenNotFavorited() {
        // 1. Arrange
        Mockito.when(favoriteDao.isFavorite(Mockito.anyLong(), Mockito.anyLong())).thenReturn(false);

        // 2. Exercise
        final boolean result = favoriteService.isFavorite(1L, 10L);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testGetFavoritesWhenNoFavorites() {
        // 1. Arrange
        Mockito.when(favoriteDao.findProductIdsByUser(Mockito.anyLong())).thenReturn(Collections.emptySet());

        // 2. Exercise
        final List<Publication> result = favoriteService.getFavorites(1L);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testGetFavoritesWhenHasFavorites() {
        // 1. Arrange
        final Set<Long> ids = new LinkedHashSet<>(List.of(10L, 11L));
        final List<Publication> pubs = List.of(buildPublication(10L, 99L), buildPublication(11L, 99L));
        Mockito.when(favoriteDao.findProductIdsByUser(Mockito.anyLong())).thenReturn(ids);
        Mockito.when(publicationDao.findByIds(ids)).thenReturn(pubs);

        // 2. Exercise
        final List<Publication> result = favoriteService.getFavorites(1L);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
    }
}
