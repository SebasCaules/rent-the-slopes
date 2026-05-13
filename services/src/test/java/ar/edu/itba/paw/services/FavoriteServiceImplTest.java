package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.persistence.FavoriteDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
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

    private Product buildProduct(final Long id, final Long providerId) {
        final Price price = buildPrice(1L, id, BigDecimal.valueOf(100), Currency.ARS,
                LocalDate.of(2020, 1, 1), null, Instant.now());
        return new Product(id, providerId, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                ProductStatus.ACTIVE, Collections.emptyList(), List.of(price));
    }

    private static Price buildPrice(final Long id, final Long productId, final BigDecimal amount,
                                    final Currency currency, final LocalDate priceFrom, final LocalDate priceTo,
                                    final Instant insertedAt) {
        final Product productStub = productId == null ? null
                : new Product(productId, null, null, null, null, null, null, null, null, null, null, null, null);
        final Price price = new Price(productStub, amount, currency, priceFrom, priceTo);
        ReflectionTestUtils.setField(price, "id", id);
        ReflectionTestUtils.setField(price, "insertedAt", insertedAt);
        return price;
    }

    @Test
    public void testAddFavoriteWhenUserIsNotProviderReturnsProduct() {
        // 1. Arrange
        final Long userId = 1L;
        final Long productId = 10L;
        final Product pub = buildProduct(productId, 99L);
        Mockito.when(productService.getProductById(productId)).thenReturn(pub);

        // 2. Exercise
        final Product result = favoriteService.addFavorite(userId, productId);

        // 3. Assert
        Assertions.assertEquals(productId, result.getId());
    }

    @Test
    public void testAddFavoriteWhenUserIsProviderReturnsException() {
        // 1. Arrange
        final Long userId = 1L;
        final Long productId = 10L;
        final Product pub = buildProduct(productId, userId);
        Mockito.when(productService.getProductById(productId)).thenReturn(pub);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class, () -> favoriteService.addFavorite(userId, productId));
    }

    @Test
    public void testAddFavoriteWhenProductNotFoundReturnsException() {
        // 1. Arrange
        final Long userId = 1L;
        final Long productId = 10L;
        Mockito.when(productService.getProductById(productId))
                .thenThrow(new ResourceNotFoundException("Product not found"));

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
        final List<Product> pubs = List.of(buildProduct(10L, 99L), buildProduct(11L, 99L));
        Mockito.when(favoriteDao.findProductIdsByUser(Mockito.anyLong(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(idPage);
        Mockito.when(productService.findByIds(ids)).thenReturn(pubs);

        // 2. Exercise
        final Page<Product> result = favoriteService.getFavorites(1L, 1);

        // 3. Assert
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
        final Product product = buildProduct(productId, viewerId);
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
        final Product product = buildProduct(productId, 99L);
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
        final Product product = buildProduct(productId, 99L);
        Mockito.when(productService.getProductById(productId)).thenReturn(product);
        Mockito.when(favoriteDao.isFavorite(viewerId, productId)).thenReturn(false);

        // 2. Exercise
        final Optional<Boolean> result = favoriteService.findFavoriteStatus(viewerId, productId);

        // 3. Assert
        Assertions.assertEquals(Optional.of(false), result);
    }

    @Test
    public void testRemoveFavoriteReturnsNormally() {
        // 1. Arrange — pure passthrough to favoriteDao.removeFavorite
        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() -> favoriteService.removeFavorite(1L, 10L));
    }

    @Test
    public void testRemoveFavoritePropagatesDaoFailureReturnsException() {
        // 1. Arrange
        Mockito.doThrow(new IllegalStateException("db unavailable"))
                .when(favoriteDao).removeFavorite(1L, 10L);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () -> favoriteService.removeFavorite(1L, 10L));
    }
}
