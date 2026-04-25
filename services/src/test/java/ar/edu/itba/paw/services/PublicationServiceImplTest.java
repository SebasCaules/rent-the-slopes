package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.exception.InvalidSizeForCategoryException;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@ExtendWith(MockitoExtension.class)
public class PublicationServiceImplTest {

    @Mock
    private PublicationDao publicationDao;

    @Mock
    private ImageService imageService;

    @InjectMocks
    private PublicationServiceImpl publicationService;

    private Publication buildPublication(final Long id, final BigDecimal priceAmount, final Currency currency) {
        final Price price = new Price(1L, id, priceAmount, currency,
                LocalDate.of(2020, 1, 1), LocalDate.of(9999, 12, 31));
        return new Publication(id, 1L, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                ProductStatus.ACTIVE, Collections.emptyList(), List.of(price));
    }

    @Test
    public void testGetPublicationByProductIdWhenExists() {
        // 1. Arrange
        final Publication publication = buildPublication(1L, BigDecimal.valueOf(100), Currency.ARS);
        Mockito.when(publicationDao.findByProductId(1L)).thenReturn(Optional.of(publication));

        // 2. Exercise
        final Publication result = publicationService.getPublicationByProductId(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1L, result.getId());
    }

    @Test
    public void testGetPublicationByProductIdWhenNotExists() {
        // 1. Arrange
        Mockito.when(publicationDao.findByProductId(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise + Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> publicationService.getPublicationByProductId(999L));
    }

    @Test
    public void testGetPublicationsByProvider() {
        // 1. Arrange
        final Publication publication = buildPublication(1L, BigDecimal.valueOf(100), Currency.ARS);
        Mockito.when(publicationDao.findByProvider(1L)).thenReturn(List.of(publication));

        // 2. Exercise
        final List<Publication> result = publicationService.getPublicationsByProvider(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
    }

    @Test
    public void testCreatePublication() {
        // 1. Arrange
        final Publication publication = buildPublication(1L, BigDecimal.valueOf(100), Currency.ARS);
        final Image image = new Image(1L, new byte[]{1}, 1);
        Mockito.when(imageService.createImage(Mockito.any())).thenReturn(image);
        Mockito.when(publicationDao.createPublication(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any(),
                Mockito.anyList(), Mockito.any(), Mockito.any()))
                .thenReturn(publication);

        // 2. Exercise
        final Publication result = publicationService.createPublication(
                1L, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                List.of(new byte[]{1}), BigDecimal.valueOf(100), Currency.ARS);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1L, result.getId());
    }

    @Test
    public void testUpdatePublicationWhenPriceChangesThenReturnsNewPrice() {
        // 1. Arrange
        final Publication current = buildPublication(1L, BigDecimal.valueOf(100), Currency.ARS);
        final Publication updated = buildPublication(1L, BigDecimal.valueOf(200), Currency.ARS);
        Mockito.when(publicationDao.findByProductId(1L))
                .thenReturn(Optional.of(current))
                .thenReturn(Optional.of(updated));
        Mockito.when(publicationDao.updateProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn(Optional.of(updated));

        // 2. Exercise
        final Publication result = publicationService.updateProduct(
                1L, 1L, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                Collections.emptyList(), BigDecimal.valueOf(200), Currency.ARS,
                ProductStatus.ACTIVE);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(0, BigDecimal.valueOf(200).compareTo(result.getCurrentPrice().getAmount()));
    }

    @Test
    public void testUpdatePublicationWhenPriceUnchangedThenReturnsSamePrice() {
        // 1. Arrange
        final Publication current = buildPublication(1L, BigDecimal.valueOf(100), Currency.ARS);
        Mockito.when(publicationDao.findByProductId(1L))
                .thenReturn(Optional.of(current))
                .thenReturn(Optional.of(current));
        Mockito.when(publicationDao.updateProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn(Optional.of(current));

        // 2. Exercise
        final Publication result = publicationService.updateProduct(
                1L, 1L, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                Collections.emptyList(), BigDecimal.valueOf(100), Currency.ARS,
                ProductStatus.ACTIVE);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(0, BigDecimal.valueOf(100).compareTo(result.getCurrentPrice().getAmount()));
    }

    @Test
    public void testFindByLocation() {
        // 1. Arrange
        final Publication publication = buildPublication(1L, BigDecimal.valueOf(100), Currency.ARS);
        Mockito.when(publicationDao.findByLocation(Location.BARILOCHE)).thenReturn(List.of(publication));

        // 2. Exercise
        final List<Publication> result = publicationService.findByLocation(Location.BARILOCHE);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(Location.BARILOCHE, result.get(0).getLocation());
    }

    @Test
    public void testExistsByIdWhenExists() {
        // 1. Arrange
        Mockito.when(publicationDao.existsById(1L)).thenReturn(true);

        // 2. Exercise
        final boolean result = publicationService.existsById(1L);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByIdWhenNotExists() {
        // 1. Arrange
        Mockito.when(publicationDao.existsById(Mockito.anyLong())).thenReturn(false);

        // 2. Exercise
        final boolean result = publicationService.existsById(999L);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testValidateSizeForCategoryWhenClothingAndSizeValid() {
        // 1. Arrange — Category.JACKET (CLOTHING group), Size.M is valid

        // 2. Exercise + Assert (no exception thrown)
        Assertions.assertDoesNotThrow(
                () -> publicationService.validateSizeForCategory(Size.M, Category.JACKET));
    }

    @Test
    public void testValidateSizeForCategoryWhenClothingAndSizeNull() {
        // 1. Arrange

        // 2. Exercise + Assert
        Assertions.assertThrows(InvalidSizeForCategoryException.class,
                () -> publicationService.validateSizeForCategory(null, Category.JACKET));
    }

    @Test
    public void testValidateSizeForCategoryWhenAccessoriesAndSizeNotNull() {
        // 1. Arrange

        // 2. Exercise + Assert
        Assertions.assertThrows(InvalidSizeForCategoryException.class,
                () -> publicationService.validateSizeForCategory(Size.M, Category.GOGGLES));
    }

    @Test
    public void testValidateSizeForCategoryWhenAccessoriesAndSizeNull() {
        // 1. Arrange

        // 2. Exercise + Assert (no exception)
        Assertions.assertDoesNotThrow(
                () -> publicationService.validateSizeForCategory(null, Category.GOGGLES));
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
                "  scarpa  ", 2, 24);

        final Page<Publication> emptyPage = new Page<>(Collections.emptyList(), 2, 24, 0);
        final CatalogCriteria[] forwarded = new CatalogCriteria[1];
        Mockito.when(publicationDao.findByCriteria(Mockito.any(CatalogCriteria.class)))
                .thenAnswer(invocation -> {
                    forwarded[0] = invocation.getArgument(0);
                    return emptyPage;
                });

        // 2. Exercise
        final Page<Publication> result = publicationService.searchCatalog(input);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(forwarded[0]);
        Assertions.assertEquals(categoryFilters, forwarded[0].getCategoryFilters());
        Assertions.assertEquals("scarpa", forwarded[0].getQuery());
        Assertions.assertEquals(2, forwarded[0].getPageNumber());
        Assertions.assertEquals(24, forwarded[0].getPageSize());
    }
}
