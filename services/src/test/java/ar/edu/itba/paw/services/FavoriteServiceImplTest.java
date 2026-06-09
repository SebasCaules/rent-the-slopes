package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.persistence.FavoriteDao;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class FavoriteServiceImplTest {

    @Mock
    private FavoriteDao favoriteDao;

    @Mock
    private ProductService productService;

    @InjectMocks
    private FavoriteServiceImpl favoriteService;

    @Test
    public void testAddFavoriteWhenProductExistsSucceeds() {
        // 1. Arrange
        final Long userId = 1L;
        final Long productId = 10L;
        Mockito.when(productService.existsById(productId)).thenReturn(true);

        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() -> favoriteService.addFavorite(userId, productId));
    }

    @Test
    public void testAddFavoriteWhenProductNotFoundThrowsResourceNotFoundException() {
        // 1. Arrange
        final Long userId = 1L;
        final Long productId = 10L;
        Mockito.when(productService.existsById(productId)).thenReturn(false);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class, () -> favoriteService.addFavorite(userId, productId));
    }

    @Test
    public void testIsFavoriteWhenFavoritedReturnsTrue() {
        // 1. Arrange
        Mockito.when(favoriteDao.isFavorite(Mockito.anyLong(), Mockito.anyLong())).thenReturn(true);

        // 2. Exercise
        final boolean result = favoriteService.isFavorite(1L, 10L);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsFavoriteWhenNotFavoritedReturnsFalse() {
        // 1. Arrange
        Mockito.when(favoriteDao.isFavorite(Mockito.anyLong(), Mockito.anyLong())).thenReturn(false);

        // 2. Exercise
        final boolean result = favoriteService.isFavorite(1L, 10L);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testGetFavoritesWhenNoFavoritesReturnsEmptyPage() {
        // 1. Arrange
        final Page<Long> emptyPage = new Page<>(Collections.emptyList(), 1, 12, 0L);
        Mockito.when(favoriteDao.findProductIdsByUser(Mockito.anyLong(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(emptyPage);

        // 2. Exercise
        final Page<Product> result = favoriteService.getFavorites(1L, 1);

        // 3. Assert
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(0L, result.getTotalCount());
    }

    @Test
    public void testGetFavoritesWhenHasFavoritesReturnsPage() {
        // 1. Arrange
        final List<Long> ids = List.of(10L, 11L);
        final Page<Long> idPage = new Page<>(ids, 1, 12, 2L);
        final List<Product> pubs = List.of(Mockito.mock(Product.class), Mockito.mock(Product.class));
        Mockito.when(favoriteDao.findProductIdsByUser(Mockito.anyLong(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(idPage);
        Mockito.when(productService.findByIdsOrdered(ids)).thenReturn(pubs);

        // 2. Exercise
        final Page<Product> result = favoriteService.getFavorites(1L, 1);

        // 3. Assert
        Assertions.assertEquals(2, result.getContent().size());
        Assertions.assertEquals(2L, result.getTotalCount());
    }

    @Test
    public void testGetFavoritesWhenPageBeyondLastClampsToLastPage() {
        // 1. Arrange — requesting page 5 of a single-page result (totalCount 2, size 12 -> 1 page) must
        // refetch the last page instead of returning an empty page (H-18 upper clamp).
        final List<Long> ids = List.of(10L, 11L);
        final Page<Long> beyondLast = new Page<>(Collections.emptyList(), 5, 12, 2L);
        final Page<Long> lastPage = new Page<>(ids, 1, 12, 2L);
        final List<Product> pubs = List.of(Mockito.mock(Product.class), Mockito.mock(Product.class));
        Mockito.when(favoriteDao.findProductIdsByUser(Mockito.anyLong(), Mockito.eq(5), Mockito.anyInt()))
                .thenReturn(beyondLast);
        Mockito.when(favoriteDao.findProductIdsByUser(Mockito.anyLong(), Mockito.eq(1), Mockito.anyInt()))
                .thenReturn(lastPage);
        Mockito.when(productService.findByIdsOrdered(ids)).thenReturn(pubs);

        // 2. Exercise
        final Page<Product> result = favoriteService.getFavorites(1L, 5);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(2, result.getContent().size());
        Assertions.assertEquals(2L, result.getTotalCount());
    }

    @Test
    public void testGetFavoritesWhenPageNormalizedReturnsFirstPage() {
        // 1. Arrange — page 0 must be treated as page 1; the eq(1) on the DAO call confirms
        // the service clamps the page argument before delegating, not just the returned metadata
        final Page<Long> emptyPage = new Page<>(Collections.emptyList(), 1, 12, 0L);
        Mockito.when(favoriteDao.findProductIdsByUser(Mockito.anyLong(), Mockito.eq(1), Mockito.anyInt()))
                .thenReturn(emptyPage);

        // 2. Exercise
        final Page<Product> result = favoriteService.getFavorites(1L, 0);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testGetFavoritesWhenNegativePageNormalizedToOneReturnsFirstPage() {
        // 1. Arrange — negative page input must clamp to 1
        final Page<Long> emptyPage = new Page<>(Collections.emptyList(), 1, 12, 0L);
        Mockito.when(favoriteDao.findProductIdsByUser(Mockito.anyLong(), Mockito.eq(1), Mockito.anyInt()))
                .thenReturn(emptyPage);

        // 2. Exercise
        final Page<Product> result = favoriteService.getFavorites(1L, -7);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }

    // --- findFavoriteStatus ---

    @Test
    public void testFindFavoriteStatusWhenViewerIsProviderReturnsEmpty() {
        // 1. Arrange
        final Long viewerId = 1L;
        final Long productId = 10L;
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getProviderId()).thenReturn(viewerId);
        Mockito.when(productService.getProductById(productId)).thenReturn(product);

        // 2. Exercise
        final Optional<Boolean> result = favoriteService.findFavoriteStatus(viewerId, productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindFavoriteStatusWhenFavoritedReturnsTrue() {
        // 1. Arrange
        final Long viewerId = 1L;
        final Long productId = 10L;
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getProviderId()).thenReturn(99L);
        Mockito.when(productService.getProductById(productId)).thenReturn(product);
        Mockito.when(favoriteDao.isFavorite(viewerId, productId)).thenReturn(true);

        // 2. Exercise
        final Optional<Boolean> result = favoriteService.findFavoriteStatus(viewerId, productId);

        // 3. Assert
        Assertions.assertEquals(Optional.of(true), result);
    }

    @Test
    public void testFindFavoriteStatusWhenNotFavoritedReturnsFalse() {
        // 1. Arrange
        final Long viewerId = 1L;
        final Long productId = 10L;
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getProviderId()).thenReturn(99L);
        Mockito.when(productService.getProductById(productId)).thenReturn(product);
        Mockito.when(favoriteDao.isFavorite(viewerId, productId)).thenReturn(false);

        // 2. Exercise
        final Optional<Boolean> result = favoriteService.findFavoriteStatus(viewerId, productId);

        // 3. Assert
        Assertions.assertEquals(Optional.of(false), result);
    }

    @Test
    public void testRemoveFavoritePropagatesDaoFailureReturnsException() {
        // 1. Arrange
        Mockito.when(productService.existsById(10L)).thenReturn(true);
        Mockito.doThrow(new IllegalStateException("db unavailable"))
                .when(favoriteDao).removeFavorite(1L, 10L);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () -> favoriteService.removeFavorite(1L, 10L));
    }

    @Test
    public void testRemoveFavoriteWhenProductDoesNotExistThrowsResourceNotFound() {
        // 1. Arrange
        final Long userId = 1L;
        final Long missingProductId = 999L;
        Mockito.when(productService.existsById(missingProductId)).thenReturn(false);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> favoriteService.removeFavorite(userId, missingProductId));
    }
}
