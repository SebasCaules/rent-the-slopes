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
    public void testCreateRestrictedImageWhenValidBytesThenReturnsProtectedImage() {
        // 1. Arrange
        final byte[] bytes = new byte[]{1, 2, 3};
        final Image expected = new Image(10L, bytes, null, true);
        Mockito.when(imageDao.createProtectedImage(bytes)).thenReturn(expected);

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
}
