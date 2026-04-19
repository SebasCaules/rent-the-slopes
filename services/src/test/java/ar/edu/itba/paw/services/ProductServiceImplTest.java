package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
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
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ProductServiceImplTest {

    @InjectMocks
    private ProductServiceImpl productService;

    @Mock
    private ProductDao productDao;

    @Test
    public void testCreateProduct() {
        // 1. Arrange
        final Long providerId = 1L;
        final String title = "[TITLE]";
        final String description = "[DESCRIPTION]";
        final Location location = Location.BARILOCHE;
        final Condition condition = Condition.NEW;
        final Size size = Size.M;
        final String brand = "[BRAND]";
        final Gender gender = Gender.UNISEX;
        final Category category = Category.JACKET;
        final List<byte[]> imagesList = Collections.emptyList();
        final Product expected = new Product(1L, providerId, title, description, location, condition, size, brand, gender, category, ProductStatus.ACTIVE, Collections.emptyList());
        Mockito.when(productDao.createProduct(Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                        Mockito.any(Location.class), Mockito.any(Condition.class), Mockito.any(Size.class),
                        Mockito.anyString(), Mockito.any(Gender.class), Mockito.any(Category.class),
                        Mockito.anyList()))
                .thenReturn(expected);

        // 2. Exercise
        final Product result = productService.createProduct(providerId, title, description, location, condition, size, brand, gender, category, imagesList);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(expected.getId(), result.getId());
        Assertions.assertEquals(expected.getProviderId(), result.getProviderId());
        Assertions.assertEquals(expected.getTitle(), result.getTitle());
        Assertions.assertEquals(expected.getDescription(), result.getDescription());
        Assertions.assertEquals(expected.getLocation(), result.getLocation());
        Assertions.assertEquals(expected.getCondition(), result.getCondition());
        Assertions.assertEquals(expected.getSize(), result.getSize());
        Assertions.assertEquals(expected.getBrand(), result.getBrand());
        Assertions.assertEquals(expected.getGender(), result.getGender());
        Assertions.assertEquals(expected.getCategory(), result.getCategory());
    }

    @Test
    public void testFindByIdWhenProductExists() {
        // 1. Arrange
        final Long productId = 1L;
        final Product expected = new Product(productId, 2L, "[TITLE]", "[DESCRIPTION]", Location.BARILOCHE, Condition.NEW, Size.M, "[BRAND]", Gender.UNISEX, Category.JACKET, ProductStatus.ACTIVE, Collections.emptyList());
        Mockito.when(productDao.findById(Mockito.anyLong())).thenReturn(Optional.of(expected));

        // 2. Exercise
        final Optional<Product> result = productService.findById(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(expected.getId(), result.get().getId());
        Assertions.assertEquals(expected.getProviderId(), result.get().getProviderId());
        Assertions.assertEquals(expected.getTitle(), result.get().getTitle());
        Assertions.assertEquals(expected.getDescription(), result.get().getDescription());
        Assertions.assertEquals(expected.getLocation(), result.get().getLocation());
        Assertions.assertEquals(expected.getCondition(), result.get().getCondition());
        Assertions.assertEquals(expected.getSize(), result.get().getSize());
        Assertions.assertEquals(expected.getBrand(), result.get().getBrand());
        Assertions.assertEquals(expected.getGender(), result.get().getGender());
        Assertions.assertEquals(expected.getCategory(), result.get().getCategory());
    }

    @Test
    public void testFindByIdWhenProductDoesNotExist() {
        // 1. Arrange
        Mockito.when(productDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Product> result = productService.findById(1L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testUpdateProductWhenProductExists() {
        // 1. Arrange
        final Long productId = 1L;
        final String updatedTitle = "[UPDATED_TITLE]";
        final String updatedDescription = "[UPDATED_DESCRIPTION]";
        final Location updatedLocation = Location.MENDOZA;
        final Condition updatedCondition = Condition.GOOD;
        final Size updatedSize = Size.L;
        final String updatedBrand = "[UPDATED_BRAND]";
        final Gender updatedGender = Gender.MEN;
        final Category updatedCategory = Category.PANTS;
        final Product expected = new Product(productId, 2L, updatedTitle, updatedDescription, updatedLocation, updatedCondition, updatedSize, updatedBrand, updatedGender, updatedCategory, ProductStatus.ACTIVE, Collections.emptyList());
        Mockito.when(productDao.updateProduct(Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                        Mockito.any(Location.class), Mockito.any(Condition.class), Mockito.any(Size.class),
                        Mockito.anyString(), Mockito.any(Gender.class), Mockito.any(Category.class)))
                .thenReturn(Optional.of(expected));

        // 2. Exercise
        final Optional<Product> result = productService.updateProduct(productId, updatedTitle, updatedDescription, updatedLocation, updatedCondition, updatedSize, updatedBrand, updatedGender, updatedCategory);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(updatedTitle, result.get().getTitle());
        Assertions.assertEquals(updatedDescription, result.get().getDescription());
        Assertions.assertEquals(updatedLocation, result.get().getLocation());
        Assertions.assertEquals(updatedCondition, result.get().getCondition());
        Assertions.assertEquals(updatedSize, result.get().getSize());
        Assertions.assertEquals(updatedBrand, result.get().getBrand());
        Assertions.assertEquals(updatedGender, result.get().getGender());
        Assertions.assertEquals(updatedCategory, result.get().getCategory());
    }

    @Test
    public void testUpdateProductWhenProductDoesNotExist() {
        // 1. Arrange
        Mockito.when(productDao.updateProduct(Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                        Mockito.any(Location.class), Mockito.any(Condition.class), Mockito.any(Size.class),
                        Mockito.anyString(), Mockito.any(Gender.class), Mockito.any(Category.class)))
                .thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Product> result = productService.updateProduct(1L, "[TITLE]", "[DESCRIPTION]", Location.BARILOCHE, Condition.NEW, Size.M, "[BRAND]", Gender.UNISEX, Category.JACKET);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

}
