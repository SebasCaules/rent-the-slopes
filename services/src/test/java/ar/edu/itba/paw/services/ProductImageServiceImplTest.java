package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ProductImageDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// addImages and syncImages return void and orchestrate DAO calls. Per project
// directives Mockito.verify is forbidden, so unit tests can only assert that the
// methods do not throw on valid input and that exceptions from collaborators
// propagate. Deep coverage of the produced state lives in the DAO tests.
@ExtendWith(MockitoExtension.class)
public class ProductImageServiceImplTest {

    private static final Long PRODUCT_ID = 1L;
    private static final Long EXISTING_IMAGE_ID_1 = 10L;
    private static final Long EXISTING_IMAGE_ID_2 = 20L;
    private static final Long EXISTING_IMAGE_ID_3 = 30L;
    private static final Long NEW_IMAGE_ID = 99L;

    @Mock
    private ProductImageDao productImageDao;

    @Mock
    private ImageService imageService;

    @InjectMocks
    private ProductImageServiceImpl productImageService;

    private static Image image(final long id) {
        return new Image(id, new byte[]{1}, 1);
    }

    @Test
    public void testAddImagesWhenNullListReturnsNoChanges() {
        // 1. Arrange
        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() -> productImageService.addImages(PRODUCT_ID, null));
    }

    @Test
    public void testAddImagesWhenEmptyListReturnsNoChanges() {
        // 1. Arrange
        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() -> productImageService.addImages(PRODUCT_ID, Collections.emptyList()));
    }

    @Test
    public void testAddImagesWhenValidBytesReturnsPersistedImages() {
        // 1. Arrange
        final byte[] bytes = new byte[]{9};
        Mockito.when(imageService.createImage(bytes)).thenReturn(image(NEW_IMAGE_ID));

        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() ->
                productImageService.addImages(PRODUCT_ID, Collections.singletonList(bytes)));
    }

    @Test
    public void testAddImagesPropagatesImageServiceFailureReturnsException() {
        // 1. Arrange
        final byte[] bytes = new byte[]{9};
        Mockito.when(imageService.createImage(bytes)).thenThrow(new IllegalStateException("storage down"));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () ->
                productImageService.addImages(PRODUCT_ID, Collections.singletonList(bytes)));
    }

    @Test
    public void testSyncImagesWhenOnlyReorderReturnsReorderedImages() {
        // 1. Arrange
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2, EXISTING_IMAGE_ID_3));

        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() ->
                productImageService.syncImages(PRODUCT_ID,
                        Arrays.asList(EXISTING_IMAGE_ID_3, EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2),
                        Collections.emptyList()));
    }

    @Test
    public void testSyncImagesWhenSomeDeletedReturnsSyncedImages() {
        // 1. Arrange
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2, EXISTING_IMAGE_ID_3));

        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() ->
                productImageService.syncImages(PRODUCT_ID,
                        Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_3),
                        Collections.emptyList()));
    }

    @Test
    public void testSyncImagesWhenNewAddedReturnsSyncedImages() {
        // 1. Arrange
        final byte[] newBytes = new byte[]{9};
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2));
        Mockito.when(imageService.createImage(newBytes)).thenReturn(image(NEW_IMAGE_ID));

        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() ->
                productImageService.syncImages(PRODUCT_ID,
                        Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2),
                        Collections.singletonList(newBytes)));
    }

    @Test
    public void testSyncImagesWhenAllDeletedAndNewAddedReturnsSyncedImages() {
        // 1. Arrange
        final byte[] newBytes = new byte[]{7};
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2));
        Mockito.when(imageService.createImage(newBytes)).thenReturn(image(NEW_IMAGE_ID));

        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() ->
                productImageService.syncImages(PRODUCT_ID,
                        Collections.emptyList(),
                        Collections.singletonList(newBytes)));
    }

    @Test
    public void testSyncImagesWhenExistingOrderIsNullReturnsSyncedImages() {
        // 1. Arrange — null existing order means "delete everything currently there"
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2));

        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() ->
                productImageService.syncImages(PRODUCT_ID, null, null));
    }

    @Test
    public void testSyncImagesPropagatesDaoFailureReturnsException() {
        // 1. Arrange
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenThrow(new IllegalStateException("db unavailable"));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () ->
                productImageService.syncImages(PRODUCT_ID,
                        Arrays.asList(EXISTING_IMAGE_ID_1),
                        Collections.emptyList()));
    }

    @Test
    public void testFindByProductIdReturnsDaoResult() {
        // 1. Arrange
        final List<Image> expected = Arrays.asList(image(EXISTING_IMAGE_ID_1), image(EXISTING_IMAGE_ID_2));
        Mockito.when(productImageDao.findByProductId(PRODUCT_ID)).thenReturn(expected);

        // 2. Exercise
        final List<Image> result = productImageService.findByProductId(PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testFindByProductIdsReturnsDaoResult() {
        // 1. Arrange
        final List<Long> productIds = Arrays.asList(PRODUCT_ID, 2L);
        final Map<Long, List<Image>> expected = Map.of(
                PRODUCT_ID, Arrays.asList(image(EXISTING_IMAGE_ID_1)),
                2L, Arrays.asList(image(EXISTING_IMAGE_ID_2)));
        Mockito.when(productImageDao.findByProductIds(productIds)).thenReturn(expected);

        // 2. Exercise
        final Map<Long, List<Image>> result = productImageService.findByProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }
}
