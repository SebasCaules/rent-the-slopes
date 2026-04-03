//package ar.edu.itba.paw.services;
//
//import ar.edu.itba.paw.models.Image;
//import ar.edu.itba.paw.persistence.ImageDao;
//import org.junit.jupiter.api.Assertions;
//import org.junit.jupiter.api.Test;
//import org.mockito.Mockito;
//import org.junit.jupiter.api.extension.ExtendWith;
//import org.mockito.Mock;
//import java.util.Optional;
//import java.util.UUID;
//import org.mockito.InjectMocks;
//import org.mockito.junit.jupiter.MockitoExtension;
//
//@ExtendWith(MockitoExtension.class)
//public class ImageServiceImplTest {
//
//    @InjectMocks
//    private ImageServiceImpl imageService;
//
//    @Mock
//    private ImageDao imageDao;
//
//    @Test
//    public void testCreateImage() {
//        // 1. Arrange
//        final UUID id = UUID.randomUUID();
//        final byte[] bytes = new byte[]{1, 2, 3};
//        final Image image = new Image(id, bytes);
//        Mockito.when(imageDao.createImage(Mockito.any(byte[].class))).thenReturn(image);
//
//        // 2. Exercise
//        final Image result = imageService.createImage(bytes);
//
//        // 3. Assert
//        Assertions.assertNotNull(result);
//        Assertions.assertEquals(id, result.getId());
//    }
//
//    @Test
//    public void testFindByIdWhenExists() {
//        // 1. Arrange
//        final UUID id = UUID.randomUUID();
//        final Image image = new Image(id, new byte[]{1, 2, 3});
//        Mockito.when(imageDao.findById(id)).thenReturn(Optional.of(image));
//
//        // 2. Exercise
//        final Optional<Image> result = imageService.findById(id);
//
//        // 3. Assert
//        Assertions.assertTrue(result.isPresent());
//        Assertions.assertEquals(id, result.get().getId());
//    }
//
//    @Test
//    public void testFindByIdWhenDoesNotExist() {
//        // 1. Arrange
//        Mockito.when(imageDao.findById(Mockito.any(UUID.class))).thenReturn(Optional.empty());
//
//        // 2. Exercise
//        final Optional<Image> result = imageService.findById(UUID.randomUUID());
//
//        // 3. Assert
//        Assertions.assertFalse(result.isPresent());
//    }
//}
