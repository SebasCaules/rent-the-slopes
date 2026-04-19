package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.persistence.ProductDao;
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

    // ===== CREATE PRODUCT TESTS =====
    @Test
    public void testCreateProductWhenCategoryAndSizeAreValid() {
        final Product expected = Mockito.mock(Product.class);
        Mockito.when(productDao.createProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.anyList()))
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
                Collections.emptyList()
        );
    }

    @Test
    public void testCreateProductWhenBrandIsNullThenAllowsCreation() {
        final Product expected = Mockito.mock(Product.class);
        Mockito.when(productDao.createProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.isNull(), Mockito.any(), Mockito.any(), Mockito.anyList()))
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
                Collections.emptyList()
        );
    }

    @Test
    public void testCreateProductWhenBrandIsBlankThenAllowsCreation() {
        final Product expected = Mockito.mock(Product.class);
        Mockito.when(productDao.createProduct(
                Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.any(), Mockito.any(), Mockito.any(),
                Mockito.anyString(), Mockito.any(), Mockito.any(), Mockito.anyList()))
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

    // ===== FIND BY LOCATION TESTS =====
    @Test
    public void testFindByLocationDelegates() {
        Mockito.when(productDao.findByLocation(Location.MENDOZA)).thenReturn(Collections.emptyList());

        final var result = productService.findByLocation(Location.MENDOZA);

        Assertions.assertNotNull(result);
        Mockito.verify(productDao).findByLocation(Location.MENDOZA);
    }
}
