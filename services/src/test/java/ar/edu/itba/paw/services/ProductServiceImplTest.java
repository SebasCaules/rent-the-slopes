package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.exception.InvalidProductException;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.services.ImageService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ProductServiceImplTest {

    @InjectMocks
    private ProductServiceImpl productService;

    @Mock
    private ProductDao productDao;

    @Mock
    private ImageService imageService;

    // ===== CREATE PRODUCT TESTS =====
    @Test
    public void testCreateProductWhenCategoryAndSizeAreValid() {
        final Product expected = Mockito.mock(Product.class);
        Mockito.when(productDao.createProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.anyList(), Mockito.any()))
                .thenReturn(expected);

        final Product result = productService.createProduct(
                1L,
                "Campera",
                "Campera de ski",
                Location.BARILOCHE,
                Condition.GOOD,
                Size.M,
                "North",
                Gender.UNISEX,
                Category.JACKET,
                Collections.emptyList()
        );

        Assertions.assertSame(expected, result);
        Mockito.verify(productDao).createProduct(
                1L,
                "Campera",
                "Campera de ski",
                Location.BARILOCHE,
                Condition.GOOD,
                Size.M,
                "North",
                Gender.UNISEX,
                Category.JACKET,
                Collections.emptyList(),
                ProductStatus.ACTIVE
        );
    }

    @Test
    public void testCreateProductWhenBrandIsNullThenAllowsCreation() {
        final Product expected = Mockito.mock(Product.class);
        Mockito.when(productDao.createProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.isNull(), Mockito.any(), Mockito.any(), Mockito.anyList(), Mockito.any()))
                .thenReturn(expected);

        final Product result = productService.createProduct(
                1L,
                "Campera",
                "Campera de ski",
                Location.BARILOCHE,
                Condition.GOOD,
                Size.M,
                null,
                Gender.UNISEX,
                Category.JACKET,
                Collections.emptyList()
        );

        Assertions.assertSame(expected, result);
        Mockito.verify(productDao).createProduct(
                1L,
                "Campera",
                "Campera de ski",
                Location.BARILOCHE,
                Condition.GOOD,
                Size.M,
                null,
                Gender.UNISEX,
                Category.JACKET,
                Collections.emptyList(),
                ProductStatus.ACTIVE
        );
    }

    @Test
    public void testCreateProductWhenBrandIsBlankThenAllowsCreation() {
        final Product expected = Mockito.mock(Product.class);
        Mockito.when(productDao.createProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.anyList(), Mockito.any()))
                .thenReturn(expected);

        final Product result = productService.createProduct(
                1L,
                "Campera",
                "Campera de ski",
                Location.BARILOCHE,
                Condition.GOOD,
                Size.M,
                "   ",
                Gender.UNISEX,
                Category.JACKET,
                Collections.emptyList()
        );

        Assertions.assertSame(expected, result);
    }

    @Test
    public void testCreateProductWhenProviderIdIsNullThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        null,
                        "Campera",
                        "Campera",
                        Location.BARILOCHE,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenProviderIdIsZeroThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        0L,
                        "Campera",
                        "Campera",
                        Location.BARILOCHE,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenProviderIdIsNegativeThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        -5L,
                        "Campera",
                        "Campera",
                        Location.BARILOCHE,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenEquipmentHasSizeThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        "Ski",
                        "Ski all mountain",
                        Location.BARILOCHE,
                        Condition.LIKE_NEW,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.SKIS,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenFootwearHasNoSizeThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        "Bota",
                        "Bota snowboard",
                        Location.BARILOCHE,
                        Condition.GOOD,
                        null,
                        "Brand",
                        Gender.UNISEX,
                        Category.SNOWBOARD_BOOTS,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenCategoryAndSizeAreIncompatibleThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        "Campera",
                        "Campera",
                        Location.BARILOCHE,
                        Condition.NEW,
                        Size.EU_40,
                        "Brand",
                        Gender.WOMEN,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenTitleIsBlankThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        "   ",
                        "Campera",
                        Location.BARILOCHE,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenTitleExceedsMaxLengthThenThrows() {
        final String titleTooLong = "a".repeat(121);

        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        titleTooLong,
                        "Campera",
                        Location.BARILOCHE,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenDescriptionExceedsMaxLengthThenThrows() {
        final String descriptionTooLong = "a".repeat(1001);

        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        "Campera",
                        descriptionTooLong,
                        Location.BARILOCHE,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenBrandExceedsMaxLengthThenThrows() {
        final String brandTooLong = "a".repeat(81);

        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        "Campera",
                        "Campera",
                        Location.BARILOCHE,
                        Condition.GOOD,
                        Size.M,
                        brandTooLong,
                        Gender.UNISEX,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenLocationIsNullThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        "Campera",
                        "Campera",
                        null,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenConditionIsNullThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        "Campera",
                        "Campera",
                        Location.BARILOCHE,
                        null,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenGenderIsNullThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        "Campera",
                        "Campera",
                        Location.BARILOCHE,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        null,
                        Category.JACKET,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testCreateProductWhenCategoryIsNullThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.createProduct(
                        1L,
                        "Campera",
                        "Campera",
                        Location.BARILOCHE,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        null,
                        Collections.emptyList()
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    // ===== FIND BY ID TESTS =====
    @Test
    public void testFindByIdWhenIdIsValid() {
        final Product expected = Mockito.mock(Product.class);
        Mockito.when(productDao.findById(5L)).thenReturn(Optional.of(expected));

        final Optional<Product> result = productService.findById(5L);

        Assertions.assertTrue(result.isPresent());
        Assertions.assertSame(expected, result.get());
        Mockito.verify(productDao).findById(5L);
    }

    @Test
    public void testFindByIdWhenIdIsNullThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.findById(null)
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testFindByIdWhenIdIsZeroThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.findById(0L)
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testFindByIdWhenIdIsNegativeThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.findById(-10L)
        );

        Mockito.verifyNoInteractions(productDao);
    }

    // ===== UPDATE PRODUCT TESTS =====
    @Test
    public void testUpdateProductWhenIdAndCategoryAndSizeAreValid() {
        final Product expected = Mockito.mock(Product.class);
        Mockito.when(productDao.updateProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any()))
                .thenReturn(Optional.of(expected));

        final Optional<Product> result = productService.updateProduct(
                8L,
                "Bota",
                "Bota ski",
                Location.USHUAIA,
                Condition.GOOD,
                Size.EU_42_5,
                "Brand",
                Gender.MEN,
                Category.SKI_BOOTS
        );

        Assertions.assertTrue(result.isPresent());
        Assertions.assertSame(expected, result.get());
    }

    @Test
    public void testUpdateProductWhenIdIsNullThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.updateProduct(
                        null,
                        "Bota",
                        "Bota",
                        Location.USHUAIA,
                        Condition.GOOD,
                        Size.EU_42,
                        "Brand",
                        Gender.MEN,
                        Category.SKI_BOOTS
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testUpdateProductWhenIdIsZeroThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.updateProduct(
                        0L,
                        "Bota",
                        "Bota",
                        Location.USHUAIA,
                        Condition.GOOD,
                        Size.EU_42,
                        "Brand",
                        Gender.MEN,
                        Category.SKI_BOOTS
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testUpdateProductWhenIdIsNegativeThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.updateProduct(
                        -3L,
                        "Bota",
                        "Bota",
                        Location.USHUAIA,
                        Condition.GOOD,
                        Size.EU_42,
                        "Brand",
                        Gender.MEN,
                        Category.SKI_BOOTS
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testUpdateProductWhenAccessoryHasSizeThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.updateProduct(
                        8L,
                        "Casco",
                        "Casco",
                        Location.USHUAIA,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.HELMET
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testUpdateProductWhenTitleIsBlankThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.updateProduct(
                        8L,
                        "   ",
                        "Casco",
                        Location.USHUAIA,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.HELMET
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testUpdateProductWhenDescriptionIsBlankThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.updateProduct(
                        8L,
                        "Casco",
                        "   ",
                        Location.USHUAIA,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.HELMET
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testUpdateProductWhenConditionIsNullThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.updateProduct(
                        8L,
                        "Casco",
                        "Casco",
                        Location.USHUAIA,
                        null,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        Category.HELMET
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testUpdateProductWhenGenderIsNullThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.updateProduct(
                        8L,
                        "Casco",
                        "Casco",
                        Location.USHUAIA,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        null,
                        Category.HELMET
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    @Test
    public void testUpdateProductWhenCategoryIsNullThenThrows() {
        Assertions.assertThrows(InvalidProductException.class, () ->
                productService.updateProduct(
                        8L,
                        "Casco",
                        "Casco",
                        Location.USHUAIA,
                        Condition.GOOD,
                        Size.M,
                        "Brand",
                        Gender.UNISEX,
                        null
                )
        );

        Mockito.verifyNoInteractions(productDao);
    }

    // ===== FIND BY LOCATION TESTS =====
    @Test
    public void testFindByLocationDelegates() {
        Mockito.when(productDao.findByLocation(Location.MENDOZA)).thenReturn(Collections.emptyList());

        final var result = productService.findByLocation(Location.MENDOZA);

        Assertions.assertNotNull(result);
        Mockito.verify(productDao).findByLocation(Location.MENDOZA);
    }

    @Test
    public void testFindByLocationWhenLocationIsNullThenThrows() {
            Assertions.assertThrows(InvalidProductException.class, () ->
                            productService.findByLocation(null)
            );

            Mockito.verifyNoInteractions(productDao);
    }
}
