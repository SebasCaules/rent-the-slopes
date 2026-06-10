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

        // 2. Exercise
        final List<Image> result = imageService.createImages(bytes);

        // 3. Assert — the service returns the batch the DAO produced, in order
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
        final Image expected = new Image(10L, bytes, true);
        Mockito.when(imageDao.createProtectedImage(bytes)).thenReturn(expected);

        // 2. Exercise
        final Image result = imageService.createRestrictedImage(bytes, 1L, 2L);

        // 3. Assert — the protected image the DAO produced is returned to the caller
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
        final Image expected = new Image(7L, bytes, true);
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
        final Image expected = new Image(7L, bytes, true);
        Mockito.when(imageDao.createProtectedImage(bytes)).thenReturn(expected);
        Mockito.doThrow(new IllegalStateException("grant unavailable"))
                .when(imageDao).grantAccess(7L, Arrays.asList(1L, 2L));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () -> imageService.createRestrictedImage(bytes, 1L, 2L));
    }

    @Test
    public void testDeleteByIdPropagatesDaoFailureReturnsException() {
        // 1. Arrange
        Mockito.doThrow(new IllegalStateException("db unavailable")).when(imageDao).deleteById(99L);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () -> imageService.deleteById(99L));
    }

    @Test
    public void testDeleteByIdsPropagatesDaoFailureReturnsException() {
        // 1. Arrange
        final List<Long> ids = Arrays.asList(10L, 20L);
        Mockito.doThrow(new IllegalStateException("db unavailable")).when(imageDao).deleteByIds(ids);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(IllegalStateException.class, () -> imageService.deleteByIds(ids));
    }

    // findViewableById was removed: the per-resource access decision now lives declaratively at the
    // web layer (ImageAccessHandler via @PreAuthorize on ImageController). The service exposes only
    // isProtected (a passthrough to the DAO — covered by ImageJpaDaoTest, not here per docs/testing.md).

    @Test
    public void testCopyImagesWhenValidIdsReturnsNewIds() {
        // 1. Arrange
        final List<Long> sourceImageIds = Arrays.asList(1L, 2L, 3L);
        final List<Long> expectedNewIds = Arrays.asList(10L, 11L, 12L);
        Mockito.when(imageDao.copyImages(sourceImageIds)).thenReturn(expectedNewIds);

        // 2. Exercise
        final List<Long> result = imageService.copyImages(sourceImageIds);

        // 3. Assert
        Assertions.assertEquals(expectedNewIds, result);
    }

    @Test
    public void testCopyImagesWhenNullInputReturnsEmpty() {
        // 1. Arrange
        // 2. Exercise
        final List<Long> result = imageService.copyImages(null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testCopyImagesWhenEmptyInputReturnsEmpty() {
        // 1. Arrange
        final List<Long> emptyList = Collections.emptyList();

        // 2. Exercise
        final List<Long> result = imageService.copyImages(emptyList);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testDetectContentTypeWhenPngBytesReturnsPng() {
        // 1. Arrange
        final byte[] pngBytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

        // 2. Exercise
        final String result = imageService.detectContentType(pngBytes);

        // 3. Assert
        Assertions.assertEquals("image/png", result);
    }

    @Test
    public void testDetectContentTypeWhenJpegBytesReturnsJpeg() {
        // 1. Arrange
        final byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00};

        // 2. Exercise
        final String result = imageService.detectContentType(jpegBytes);

        // 3. Assert
        Assertions.assertEquals("image/jpeg", result);
    }

    @Test
    public void testDetectContentTypeWhenGifBytesReturnsGif() {
        // 1. Arrange
        final byte[] gifBytes = new byte[]{0x47, 0x49, 0x46, 0x38, 0x39, 0x61};

        // 2. Exercise
        final String result = imageService.detectContentType(gifBytes);

        // 3. Assert
        Assertions.assertEquals("image/gif", result);
    }

    @Test
    public void testDetectContentTypeWhenWebpBytesReturnsWebp() {
        // 1. Arrange
        final byte[] webpBytes = new byte[]{
            0x52, 0x49, 0x46, 0x46, // "RIFF"
            0x00, 0x00, 0x00, 0x00, // Size (doesn't matter for detection)
            0x57, 0x45, 0x42, 0x50  // "WEBP"
        };

        // 2. Exercise
        final String result = imageService.detectContentType(webpBytes);

        // 3. Assert
        Assertions.assertEquals("image/webp", result);
    }

    @Test
    public void testDetectContentTypeWhenPdfBytesReturnsPdf() {
        // 1. Arrange
        final byte[] pdfBytes = new byte[]{0x25, 0x50, 0x44, 0x46, 0x2D, 0x31, 0x2E}; // "%PDF-1."

        // 2. Exercise
        final String result = imageService.detectContentType(pdfBytes);

        // 3. Assert
        Assertions.assertEquals("application/pdf", result);
    }

    @Test
    public void testDetectContentTypeWhenInvalidBytesReturnsOctetStream() {
        // 1. Arrange
        final byte[] invalidBytes = new byte[]{0x00, 0x01, 0x02}; // Less than 4 bytes

        // 2. Exercise
        final String result = imageService.detectContentType(invalidBytes);

        // 3. Assert
        Assertions.assertEquals("application/octet-stream", result);
    }

    @Test
    public void testDetectContentTypeWhenNullOrEmptyReturnsOctetStream() {
        // 1. Test null input
        // 2. Exercise
        final String resultNull = imageService.detectContentType(null);

        // 3. Assert
        Assertions.assertEquals("application/octet-stream", resultNull);

        // 1. Test empty input
        // 2. Exercise
        final String resultEmpty = imageService.detectContentType(new byte[]{});

        // 3. Assert
        Assertions.assertEquals("application/octet-stream", resultEmpty);
    }
}
