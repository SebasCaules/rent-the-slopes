package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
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
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ImageServiceImplTest {

    @InjectMocks
    private ImageServiceImpl imageService;

    @Mock
    private ImageDao imageDao;

    @Test
    public void testCreateImageWhenValidBytesThenReturnsCreatedImage() {
        // 1. Arrange
        final byte[] bytes = new byte[]{1, 2, 3};
        final Image expected = new Image(55L, bytes);
        Mockito.when(imageDao.createImage(bytes)).thenReturn(expected);

        // 2. Exercise
        final Image result = imageService.createImage(bytes);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(55L, result.getId());
        Assertions.assertArrayEquals(bytes, result.getBytes());
    }

    @Test
    public void testCreateImagesWhenValidBytesThenReturnsCreatedImagesInOrder() {
        // 1. Arrange
        final byte[] bytes1 = new byte[]{1, 2, 3};
        final byte[] bytes2 = new byte[]{4, 5, 6};
        final List<byte[]> bytes = Arrays.asList(bytes1, bytes2);
        final List<Image> expected = Arrays.asList(new Image(55L, bytes1), new Image(56L, bytes2));
        Mockito.when(imageDao.createImages(bytes)).thenReturn(expected);
        Mockito.lenient().when(imageDao.createImage(Mockito.any(byte[].class)))
                .thenThrow(new IllegalStateException("single insert should not be used"));

        // 2. Exercise
        final List<Image> result = imageService.createImages(bytes);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testCreateImagesWhenEmptyReturnsEmpty() {
        // 1. Arrange
        // 2. Exercise
        final List<Image> result = imageService.createImages(Collections.emptyList());

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testCreateRestrictedImageWhenValidBytesThenReturnsProtectedImage() {
        // 1. Arrange
        final byte[] bytes = new byte[]{1, 2, 3};
        final Image expected = new Image(10L, bytes, null, true);
        Mockito.when(imageDao.createProtectedImage(bytes)).thenReturn(expected);
        Mockito.lenient().doThrow(new IllegalStateException("single grant should not be used"))
                .when(imageDao).grantAccess(Mockito.anyLong(), Mockito.anyLong());

        // 2. Exercise
        final Image result = imageService.createRestrictedImage(bytes, 1L, 2L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(10L, result.getId());
        Assertions.assertTrue(result.isProtected());
    }

    @Test
    public void testFindByIdWhenImageExistsThenReturnsImage() {
        // 1. Arrange
        final Long id = 1L;
        final Image image = new Image(id, new byte[]{1, 2, 3});
        Mockito.when(imageDao.findById(id)).thenReturn(Optional.of(image));

        // 2. Exercise
        final Optional<Image> result = imageService.findById(id);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(id, result.get().getId());
    }

    @Test
    public void testFindByIdWhenImageDoesNotExistThenReturnsEmpty() {
        // 1. Arrange
        Mockito.when(imageDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Image> result = imageService.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testHasAccessWhenGrantExistsThenReturnsTrue() {
        // 1. Arrange
        final Long imageId = 5L;
        final Long userId = 42L;
        Mockito.when(imageDao.hasAccess(imageId, userId)).thenReturn(true);

        // 2. Exercise
        final boolean result = imageService.hasAccess(imageId, userId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasAccessWhenNoGrantThenReturnsFalse() {
        // 1. Arrange
        final Long imageId = 5L;
        final Long userId = 99L;
        Mockito.when(imageDao.hasAccess(imageId, userId)).thenReturn(false);

        // 2. Exercise
        final boolean result = imageService.hasAccess(imageId, userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testCreateRestrictedImageWhenNoGrantedUsersThenReturnsImage() {
        // 1. Arrange — varargs invoked with zero ids; the loop body never runs
        final byte[] bytes = new byte[]{4, 5};
        final Image expected = new Image(7L, bytes, null, true);
        Mockito.when(imageDao.createProtectedImage(bytes)).thenReturn(expected);

        // 2. Exercise
        final Image result = imageService.createRestrictedImage(bytes);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(7L, result.getId());
        Assertions.assertTrue(result.isProtected());
    }

    @Test
    public void testCreateRestrictedImageWhenGrantBatchFailsReturnsException() {
        // 1. Arrange
        final byte[] bytes = new byte[]{4, 5};
        final Image expected = new Image(7L, bytes, null, true);
        Mockito.when(imageDao.createProtectedImage(bytes)).thenReturn(expected);
        Mockito.doThrow(new IllegalStateException("grant unavailable"))
                .when(imageDao).grantAccess(7L, Arrays.asList(1L, 2L));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () -> imageService.createRestrictedImage(bytes, 1L, 2L));
    }

    @Test
    public void testDeleteByIdReturnsNormally() {
        // 1. Arrange
        // 2. Exercise & 3. Assert — delegates to dao.deleteById, no return value
        Assertions.assertDoesNotThrow(() -> imageService.deleteById(99L));
    }

    @Test
    public void testDeleteByIdPropagatesDaoFailureReturnsException() {
        // 1. Arrange
        Mockito.doThrow(new IllegalStateException("db unavailable")).when(imageDao).deleteById(99L);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () -> imageService.deleteById(99L));
    }

    @Test
    public void testDeleteByIdsReturnsNormally() {
        // 1. Arrange
        final List<Long> ids = Arrays.asList(10L, 20L);
        Mockito.lenient().doThrow(new IllegalStateException("single delete should not be used"))
                .when(imageDao).deleteById(Mockito.anyLong());

        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() -> imageService.deleteByIds(ids));
    }

    @Test
    public void testDeleteByIdsPropagatesDaoFailureReturnsException() {
        // 1. Arrange
        final List<Long> ids = Arrays.asList(10L, 20L);
        Mockito.doThrow(new IllegalStateException("db unavailable")).when(imageDao).deleteByIds(ids);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () -> imageService.deleteByIds(ids));
    }
}
