package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
import ar.edu.itba.paw.services.dto.AccessibleImage;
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
    public void testFindAccessibleWhenImageOfPublicationThenReturnedAsPublicForAnonymous() {
        // 1. Arrange
        final Long imageId = 1L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfPublication(imageId)).thenReturn(true);

        // 2. Exercise
        final Optional<AccessibleImage> result = imageService.findAccessible(imageId, null);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(imageId, result.get().getImage().getId());
        Assertions.assertFalse(result.get().isPrivateImage());
    }

    @Test
    public void testFindAccessibleWhenImageNotFoundThenEmpty() {
        // 1. Arrange
        Mockito.when(imageDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<AccessibleImage> result = imageService.findAccessible(999L, 42L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindAccessibleWhenAnonymousAndPaymentProofThenEmpty() {
        // 1. Arrange
        final Long imageId = 2L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfPublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
                .thenReturn(Optional.of(new long[]{42L, 43L}));

        // 2. Exercise
        final Optional<AccessibleImage> result = imageService.findAccessible(imageId, null);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindAccessibleWhenViewerIsRenterThenReturnedAsPrivate() {
        // 1. Arrange
        final Long imageId = 2L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfPublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
                .thenReturn(Optional.of(new long[]{42L, 43L}));

        // 2. Exercise
        final Optional<AccessibleImage> result = imageService.findAccessible(imageId, 42L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertTrue(result.get().isPrivateImage());
    }

    @Test
    public void testFindAccessibleWhenViewerIsProviderThenReturnedAsPrivate() {
        // 1. Arrange
        final Long imageId = 2L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfPublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
                .thenReturn(Optional.of(new long[]{42L, 43L}));

        // 2. Exercise
        final Optional<AccessibleImage> result = imageService.findAccessible(imageId, 43L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertTrue(result.get().isPrivateImage());
    }

    @Test
    public void testFindAccessibleWhenViewerIsThirdPartyThenEmpty() {
        // 1. Arrange
        final Long imageId = 2L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfPublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
                .thenReturn(Optional.of(new long[]{42L, 43L}));

        // 2. Exercise
        final Optional<AccessibleImage> result = imageService.findAccessible(imageId, 999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindAccessibleWhenProfilePictureThenReturnedAsPublic() {
        // 1. Arrange
        final Long imageId = 3L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfPublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(true);

        // 2. Exercise
        final Optional<AccessibleImage> result = imageService.findAccessible(imageId, null);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertFalse(result.get().isPrivateImage());
    }

    @Test
    public void testFindAccessibleWhenOrphanImageThenEmpty() {
        // 1. Arrange
        final Long imageId = 4L;
        final Image image = new Image(imageId, new byte[]{1});
        Mockito.when(imageDao.findById(imageId)).thenReturn(Optional.of(image));
        Mockito.when(imageDao.isImageOfPublication(imageId)).thenReturn(false);
        Mockito.when(imageDao.isProfilePicture(imageId)).thenReturn(false);
        Mockito.when(imageDao.findRentParticipantsByPaymentImageId(imageId))
                .thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<AccessibleImage> result = imageService.findAccessible(imageId, 42L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }
}
