package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.CatalogCriteria;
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
import ar.edu.itba.paw.models.exception.InvalidSizeForCategoryException;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@ExtendWith(MockitoExtension.class)
public class ProductServiceImplTest {

    @Mock
    private ProductDao productDao;

    @Mock
    private PriceService priceService;

    @Mock
    private ProductImageService productImageService;

    @InjectMocks
    private ProductServiceImpl productService;

    private Product buildShell(final Long id) {
        return new Product(id, 1L, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                ProductStatus.ACTIVE, Collections.emptyList(), Collections.emptyList());
    }

    private Price buildDefaultPrice(final Long productId, final BigDecimal amount, final Currency currency) {
        return new Price(1L, productId, amount, currency,
                LocalDate.of(2020, 1, 1), null, Instant.now());
    }

    private Product buildPartialWithPrice(final Long id, final Price price) {
        return new Product(id, 1L, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                ProductStatus.ACTIVE, Collections.emptyList(), List.of(price));
    }

    private void mockAssemble(final Long productId, final Product shell, final List<Price> prices) {
        Mockito.when(productDao.findById(productId)).thenReturn(Optional.of(shell));
        Mockito.when(priceService.findByProductId(productId)).thenReturn(prices);
        Mockito.when(productImageService.findByProductId(productId)).thenReturn(Collections.emptyList());
    }

    @Test
    public void testGetProductByIdWhenExists() {
        // 1. Arrange
        final Product shell = buildShell(1L);
        final Price price = buildDefaultPrice(1L, BigDecimal.valueOf(100), Currency.ARS);
        mockAssemble(1L, shell, List.of(price));

        // 2. Exercise
        final Product result = productService.getProductById(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1L, result.getId());
        Assertions.assertFalse(result.getPrices().isEmpty());
    }

    @Test
    public void testGetProductByIdWhenNotExists() {
        // 1. Arrange
        Mockito.when(productDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise + Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> productService.getProductById(999L));
    }

    @Test
    public void testGetProductsByProvider() {
        // 1. Arrange
        final Price price = buildDefaultPrice(1L, BigDecimal.valueOf(100), Currency.ARS);
        final Product partial = buildPartialWithPrice(1L, price);
        final Page<Product> daoPage = new Page<>(List.of(partial), 1, 12, 1L);
        Mockito.when(productDao.findByProvider(Mockito.anyLong(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(daoPage);
        Mockito.when(productImageService.findByProductIds(Mockito.anyCollection()))
                .thenReturn(Collections.emptyMap());

        // 2. Exercise
        final Page<Product> result = productService.getProductsByProvider(1L, 1);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(0, BigDecimal.valueOf(100).compareTo(result.getContent().get(0).getEffectivePriceAt(java.time.LocalDate.now()).getAmount()));
    }

    @Test
    public void testGetProductsByProviderWhenPageNormalized() {
        // 1. Arrange — page 0 must be treated as page 1
        final Page<Product> daoPage = new Page<>(Collections.emptyList(), 1, 12, 0L);
        Mockito.when(productDao.findByProvider(Mockito.anyLong(), Mockito.eq(1), Mockito.anyInt()))
                .thenReturn(daoPage);

        // 2. Exercise
        final Page<Product> result = productService.getProductsByProvider(1L, 0);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testCreateProduct() {
        // 1. Arrange
        final Product shell = buildShell(1L);
        final Price price = buildDefaultPrice(1L, BigDecimal.valueOf(100), Currency.ARS);
        Mockito.when(productDao.createProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any()))
                .thenReturn(shell);
        Mockito.when(priceService.createPrice(
                Mockito.anyLong(), Mockito.any(), Mockito.any(),
                Mockito.any(LocalDate.class), Mockito.isNull()))
                .thenReturn(price);
        mockAssemble(1L, shell, List.of(price));

        // 2. Exercise
        final Product result = productService.createProduct(
                1L, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                List.of(new byte[]{1}), BigDecimal.valueOf(100), Currency.ARS,
                Collections.emptyList());

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1L, result.getId());
        Assertions.assertFalse(result.getPrices().isEmpty());
    }

    @Test
    public void testUpdateProductWhenPriceChangesThenReturnsNewPrice() {
        // 1. Arrange
        final Product shell = buildShell(1L);
        final Price price100 = buildDefaultPrice(1L, BigDecimal.valueOf(100), Currency.ARS);
        final Price price200 = buildDefaultPrice(1L, BigDecimal.valueOf(200), Currency.ARS);
        Mockito.when(productDao.findById(1L)).thenReturn(Optional.of(shell));
        Mockito.when(priceService.findEffectiveDefaultPrice(1L)).thenReturn(Optional.of(price100));
        Mockito.when(priceService.findCurrentEffectiveSpecialPrices(1L)).thenReturn(Collections.emptyList());
        Mockito.when(priceService.findByProductId(1L)).thenReturn(List.of(price200));
        Mockito.when(productImageService.findByProductId(1L)).thenReturn(Collections.emptyList());
        Mockito.when(productDao.updateProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn(Optional.of(shell));

        // 2. Exercise
        final Product result = productService.updateProduct(
                1L, 1L, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                Collections.emptyList(), Collections.emptyList(), BigDecimal.valueOf(200), Currency.ARS,
                ProductStatus.ACTIVE, Collections.emptyList());

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(0, BigDecimal.valueOf(200).compareTo(result.getEffectivePriceAt(java.time.LocalDate.now()).getAmount()));
    }

    @Test
    public void testUpdateProductWhenPriceUnchangedThenReturnsSamePrice() {
        // 1. Arrange
        final Product shell = buildShell(1L);
        final Price price100 = buildDefaultPrice(1L, BigDecimal.valueOf(100), Currency.ARS);
        Mockito.when(productDao.findById(1L)).thenReturn(Optional.of(shell));
        Mockito.when(priceService.findEffectiveDefaultPrice(1L)).thenReturn(Optional.of(price100));
        Mockito.when(priceService.findCurrentEffectiveSpecialPrices(1L)).thenReturn(Collections.emptyList());
        Mockito.when(priceService.findByProductId(1L)).thenReturn(List.of(price100));
        Mockito.when(productImageService.findByProductId(1L)).thenReturn(Collections.emptyList());
        Mockito.when(productDao.updateProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn(Optional.of(shell));

        // 2. Exercise
        final Product result = productService.updateProduct(
                1L, 1L, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                Collections.emptyList(), Collections.emptyList(), BigDecimal.valueOf(100), Currency.ARS,
                ProductStatus.ACTIVE, Collections.emptyList());

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(0, BigDecimal.valueOf(100).compareTo(result.getEffectivePriceAt(java.time.LocalDate.now()).getAmount()));
    }

    @Test
    public void testFindByLocation() {
        // 1. Arrange
        final Price price = buildDefaultPrice(1L, BigDecimal.valueOf(100), Currency.ARS);
        final Product partial = buildPartialWithPrice(1L, price);
        Mockito.when(productDao.findByLocation(Location.BARILOCHE)).thenReturn(List.of(partial));
        Mockito.when(productImageService.findByProductIds(Mockito.anyCollection()))
                .thenReturn(Collections.emptyMap());

        // 2. Exercise
        final List<Product> result = productService.findByLocation(Location.BARILOCHE);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(Location.BARILOCHE, result.get(0).getLocation());
        Assertions.assertEquals(0, BigDecimal.valueOf(100).compareTo(result.get(0).getEffectivePriceAt(java.time.LocalDate.now()).getAmount()));
    }

    @Test
    public void testExistsByIdWhenExists() {
        // 1. Arrange
        Mockito.when(productDao.existsById(1L)).thenReturn(true);

        // 2. Exercise
        final boolean result = productService.existsById(1L);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByIdWhenNotExists() {
        // 1. Arrange
        Mockito.when(productDao.existsById(Mockito.anyLong())).thenReturn(false);

        // 2. Exercise
        final boolean result = productService.existsById(999L);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testValidateSizeForCategoryWhenClothingAndSizeValid() {
        // 1. Arrange — Category.JACKET (CLOTHING group), Size.M is valid

        // 2. Exercise + Assert (no exception thrown)
        Assertions.assertDoesNotThrow(
                () -> productService.validateSizeForCategory(Size.M, Category.JACKET));
    }

    @Test
    public void testValidateSizeForCategoryWhenClothingAndSizeNull() {
        // 1. Arrange

        // 2. Exercise + Assert
        Assertions.assertThrows(InvalidSizeForCategoryException.class,
                () -> productService.validateSizeForCategory(null, Category.JACKET));
    }

    @Test
    public void testValidateSizeForCategoryWhenAccessoriesAndSizeNotNull() {
        // 1. Arrange

        // 2. Exercise + Assert
        Assertions.assertThrows(InvalidSizeForCategoryException.class,
                () -> productService.validateSizeForCategory(Size.M, Category.GOGGLES));
    }

    @Test
    public void testValidateSizeForCategoryWhenAccessoriesAndSizeNull() {
        // 1. Arrange

        // 2. Exercise + Assert (no exception)
        Assertions.assertDoesNotThrow(
                () -> productService.validateSizeForCategory(null, Category.GOGGLES));
    }

    @Test
    public void testSearchCatalogPassesCategoryFiltersThrough() {
        // 1. Arrange
        final Map<Category, Set<Size>> categoryFilters = new LinkedHashMap<>();
        categoryFilters.put(Category.JACKET, Set.of(Size.S, Size.M));
        categoryFilters.put(Category.HELMET, Collections.emptySet());

        final CatalogCriteria input = new CatalogCriteria(
                Collections.emptyList(), categoryFilters,
                Collections.emptyList(), Collections.emptyList(),
                null, "  scarpa  ", 2);

        final Page<Product> emptyPage = new Page<>(Collections.emptyList(), 2, CatalogCriteria.PAGE_SIZE, 0);
        final CatalogCriteria[] forwarded = new CatalogCriteria[1];
        Mockito.when(productDao.findByCriteria(Mockito.any(CatalogCriteria.class)))
                .thenAnswer(invocation -> {
                    forwarded[0] = invocation.getArgument(0);
                    return emptyPage;
                });

        // 2. Exercise
        final Page<Product> result = productService.searchCatalog(input);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(forwarded[0]);
        Assertions.assertEquals(categoryFilters, forwarded[0].getCategoryFilters());
        Assertions.assertEquals("scarpa", forwarded[0].getQuery());
        Assertions.assertEquals(2, forwarded[0].getPageNumber());
        Assertions.assertEquals(CatalogCriteria.PAGE_SIZE, forwarded[0].getPageSize());
    }
}
