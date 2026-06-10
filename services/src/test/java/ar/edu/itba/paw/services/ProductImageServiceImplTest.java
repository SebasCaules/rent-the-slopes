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

    private static Image image(final Long id) {
        return new Image(id, new byte[]{1});
    }

    // --- addImages ---

    @Test
    public void testAddImagesWhenNullListReturnsEmpty() {
        // 1. Arrange
        // 2. Exercise
        final List<Long> result = productImageService.addImages(PRODUCT_ID, null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testAddImagesWhenEmptyListReturnsEmpty() {
        // 1. Arrange
        // 2. Exercise
        final List<Long> result = productImageService.addImages(PRODUCT_ID, Collections.emptyList());

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testAddImagesWhenValidBytesReturnsCreatedIds() {
        // 1. Arrange
        final byte[] bytes1 = new byte[]{9};
        final byte[] bytes2 = new byte[]{8};
        final Long newImageId2 = 100L;
        final List<byte[]> bytes = Arrays.asList(bytes1, bytes2);
        Mockito.when(imageService.createImages(bytes)).thenReturn(Arrays.asList(image(NEW_IMAGE_ID), image(newImageId2)));

        // 2. Exercise
        final List<Long> result = productImageService.addImages(PRODUCT_ID, bytes);

        // 3. Assert — the ids of the created images are returned in order
        Assertions.assertEquals(Arrays.asList(NEW_IMAGE_ID, newImageId2), result);
    }

    @Test
    public void testAddImagesPropagatesImageServiceFailureReturnsException() {
        // 1. Arrange
        final byte[] bytes = new byte[]{9};
        final List<byte[]> imageBytes = Collections.singletonList(bytes);
        Mockito.when(imageService.createImages(imageBytes)).thenThrow(new IllegalStateException("storage down"));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () ->
                productImageService.addImages(PRODUCT_ID, imageBytes));
    }

    // --- syncImages ---

    @Test
    public void testSyncImagesWhenOnlyReorderReturnsNewOrder() {
        // 1. Arrange
        final List<Long> newOrder = Arrays.asList(EXISTING_IMAGE_ID_3, EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2);
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2, EXISTING_IMAGE_ID_3));

        // 2. Exercise
        final List<Long> result = productImageService.syncImages(PRODUCT_ID, newOrder, Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(newOrder, result);
    }

    @Test
    public void testSyncImagesWhenSomeDeletedReturnsKeptIds() {
        // 1. Arrange
        final List<Long> kept = Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_3);
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2, EXISTING_IMAGE_ID_3));

        // 2. Exercise
        final List<Long> result = productImageService.syncImages(PRODUCT_ID, kept, Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(kept, result);
    }

    @Test
    public void testSyncImagesWhenNewAddedReturnsExistingPlusNew() {
        // 1. Arrange
        final byte[] newBytes = new byte[]{9};
        final List<Long> existingOrder = Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2);
        final List<byte[]> newImageBytes = Collections.singletonList(newBytes);
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(existingOrder);
        Mockito.when(imageService.createImages(newImageBytes)).thenReturn(Collections.singletonList(image(NEW_IMAGE_ID)));

        // 2. Exercise
        final List<Long> result = productImageService.syncImages(PRODUCT_ID, existingOrder, newImageBytes);

        // 3. Assert — kept ids preserve their order and the newly created id is appended last
        Assertions.assertEquals(Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2, NEW_IMAGE_ID), result);
    }

    @Test
    public void testSyncImagesWhenAllDeletedAndNewAddedReturnsOnlyNew() {
        // 1. Arrange
        final byte[] newBytes = new byte[]{7};
        final List<byte[]> newImageBytes = Collections.singletonList(newBytes);
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2));
        Mockito.when(imageService.createImages(newImageBytes)).thenReturn(Collections.singletonList(image(NEW_IMAGE_ID)));

        // 2. Exercise
        final List<Long> result = productImageService.syncImages(PRODUCT_ID, Collections.emptyList(), newImageBytes);

        // 3. Assert — with every existing image removed, only the newly created id remains
        Assertions.assertEquals(Collections.singletonList(NEW_IMAGE_ID), result);
    }

    @Test
    public void testSyncImagesWhenExistingOrderIsNullReturnsEmpty() {
        // 1. Arrange
        Mockito.when(productImageDao.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2));

        // 2. Exercise
        final List<Long> result = productImageService.syncImages(PRODUCT_ID, null, null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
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

    // --- findByProductIds ---

    @Test
    public void testFindByProductIdsReturnsDaoResult() {
        // 1. Arrange
        final List<Long> productIds = Arrays.asList(PRODUCT_ID, 2L);
        final Map<Long, List<Long>> expected = Map.of(
                PRODUCT_ID, Arrays.asList(EXISTING_IMAGE_ID_1),
                2L, Arrays.asList(EXISTING_IMAGE_ID_2));
        Mockito.when(productImageDao.findByProductIds(productIds)).thenReturn(expected);

        // 2. Exercise
        final Map<Long, List<Long>> result = productImageService.findByProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    // --- attachImageIds ---

    @Test
    public void testAttachImageIdsWhenValidIdsReturnsSameIdsInOrder() {
        // 1. Arrange
        final List<Long> inputIds = Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_3, EXISTING_IMAGE_ID_2);
        final List<Long> expectedIds = Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_3, EXISTING_IMAGE_ID_2);
        
        // 2. Exercise
        final List<Long> result = productImageService.attachImageIds(PRODUCT_ID, inputIds);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result);
    }

    @Test
    public void testAttachImageIdsWhenNullInputReturnsEmpty() {
        // 1. Arrange
        // 2. Exercise
        final List<Long> result = productImageService.attachImageIds(PRODUCT_ID, null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testAttachImageIdsWhenEmptyInputReturnsEmpty() {
        // 1. Arrange
        // 2. Exercise
        final List<Long> result = productImageService.attachImageIds(PRODUCT_ID, Collections.emptyList());
        
        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // --- findCoverImageIdsByProductIds ---

    @Test
    public void testFindCoverImageIdsByProductIdsWhenProductsHaveImagesReturnsCovers() {
        // 1. Arrange
        final List<Long> productIds = Arrays.asList(PRODUCT_ID, 2L);
        final Map<Long, List<Long>> imagesByProduct = Map.of(
                PRODUCT_ID, Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2),
                2L, Arrays.asList(EXISTING_IMAGE_ID_3));
        Mockito.when(productImageDao.findByProductIds(productIds)).thenReturn(imagesByProduct);

        // 2. Exercise
        final Map<Long, Long> result = productImageService.findCoverImageIdsByProductIds(productIds);

        // 3. Assert
        final Map<Long, Long> expected = Map.of(
                PRODUCT_ID, EXISTING_IMAGE_ID_1, // First image is the cover
                2L, EXISTING_IMAGE_ID_3);       // First image is the cover
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testFindCoverImageIdsByProductIdsWhenProductsHaveNoImagesReturnsEmptyMap() {
        // 1. Arrange
        final List<Long> productIds = Arrays.asList(PRODUCT_ID, 2L);
        final Map<Long, List<Long>> imagesByProduct = Map.of(
                PRODUCT_ID, Collections.emptyList(), // No images for this product
                2L, Arrays.asList());               // Empty list for this product
        Mockito.when(productImageDao.findByProductIds(productIds)).thenReturn(imagesByProduct);

        // 2. Exercise
        final Map<Long, Long> result = productImageService.findCoverImageIdsByProductIds(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty()); // Products with no images should not appear in result
    }

    @Test
    public void testFindCoverImageIdsByProductIdsWhenProductsHaveNullImageListsAlsoSkipped() {
        // 1. Arrange
        final List<Long> productIds = Arrays.asList(PRODUCT_ID, 2L, 3L);
        final Map<Long, List<Long>> imagesByProduct = new java.util.HashMap<>();
        imagesByProduct.put(PRODUCT_ID, Arrays.asList(EXISTING_IMAGE_ID_1, EXISTING_IMAGE_ID_2)); // Has images
        imagesByProduct.put(2L, Collections.emptyList());                                        // No images for this product
        imagesByProduct.put(3L, null);                                                          // Null list for this product
        Mockito.when(productImageDao.findByProductIds(productIds)).thenReturn(imagesByProduct);

        // 2. Exercise
        final Map<Long, Long> result = productImageService.findCoverImageIdsByProductIds(productIds);

        // 3. Assert
        final Map<Long, Long> expected = Map.of(
                PRODUCT_ID, EXISTING_IMAGE_ID_1); // Only products with images should appear in result
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testFindCoverImageIdsByProductIdsWhenEmptyInputReturnsEmptyMap() {
        // 1. Arrange
        final List<Long> emptyProductIds = Collections.emptyList();

        // 2. Exercise
        final Map<Long, Long> result = productImageService.findCoverImageIdsByProductIds(emptyProductIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindCoverImageIdsByProductIdsWhenNullInputReturnsEmptyMap() {
        // 1. Arrange
        // 2. Exercise
        final Map<Long, Long> result = productImageService.findCoverImageIdsByProductIds(null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }
}
