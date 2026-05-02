package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ProductImageDao;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;

@ExtendWith(MockitoExtension.class)
public class ProductImageServiceImplTest {

    @Mock
    private ProductImageDao productImageDao;

    @Mock
    private ImageService imageService;

    @InjectMocks
    private ProductImageServiceImpl productImageService;

    private Image image(final long id) {
        return new Image(id, new byte[]{1}, 1);
    }

    @Test
    public void testSyncImagesWhenOnlyReorder() {
        // 1. Arrange
        Mockito.when(productImageDao.getImageIdsByProductId(1L))
                .thenReturn(Arrays.asList(10L, 20L, 30L));

        // 2. Exercise
        productImageService.syncImages(1L, Arrays.asList(30L, 10L, 20L), Collections.emptyList());

        // 3. Assert
        Mockito.verify(productImageDao, Mockito.never()).removeFromProduct(Mockito.any(), Mockito.any());
        Mockito.verify(productImageDao).setOrder(1L, Arrays.asList(30L, 10L, 20L));
        Mockito.verify(imageService, Mockito.never()).deleteById(Mockito.any());
    }

    @Test
    public void testSyncImagesWhenSomeDeleted() {
        // 1. Arrange
        Mockito.when(productImageDao.getImageIdsByProductId(1L))
                .thenReturn(Arrays.asList(10L, 20L, 30L));

        // 2. Exercise
        productImageService.syncImages(1L, Arrays.asList(10L, 30L), Collections.emptyList());

        // 3. Assert
        Mockito.verify(productImageDao).removeFromProduct(1L, Collections.singletonList(20L));
        Mockito.verify(productImageDao).setOrder(1L, Arrays.asList(10L, 30L));
        Mockito.verify(imageService).deleteById(20L);
    }

    @Test
    public void testSyncImagesWhenNewAdded() {
        // 1. Arrange
        final byte[] newBytes = new byte[]{9};
        final Image newImage = image(99L);
        Mockito.when(productImageDao.getImageIdsByProductId(1L))
                .thenReturn(Arrays.asList(10L, 20L));
        Mockito.when(imageService.createImage(newBytes)).thenReturn(newImage);

        // 2. Exercise
        productImageService.syncImages(1L, Arrays.asList(10L, 20L), Collections.singletonList(newBytes));

        // 3. Assert
        Mockito.verify(productImageDao, Mockito.never()).removeFromProduct(Mockito.any(), Mockito.any());
        Mockito.verify(productImageDao).setOrder(1L, Arrays.asList(10L, 20L));
        Mockito.verify(productImageDao).addImages(1L, Collections.singletonList(newImage));
        Mockito.verify(imageService, Mockito.never()).deleteById(Mockito.any());
    }

    @Test
    public void testSyncImagesWhenAllDeletedAndNewAdded() {
        // 1. Arrange
        final byte[] newBytes = new byte[]{7};
        final Image newImage = image(77L);
        Mockito.when(productImageDao.getImageIdsByProductId(1L))
                .thenReturn(Arrays.asList(10L, 20L));
        Mockito.when(imageService.createImage(newBytes)).thenReturn(newImage);

        // 2. Exercise
        productImageService.syncImages(1L, Collections.emptyList(), Collections.singletonList(newBytes));

        // 3. Assert
        Mockito.verify(productImageDao).removeFromProduct(1L, Arrays.asList(10L, 20L));
        Mockito.verify(productImageDao, Mockito.never()).setOrder(Mockito.any(), Mockito.any());
        Mockito.verify(productImageDao).addImages(1L, Collections.singletonList(newImage));
        Mockito.verify(imageService).deleteById(10L);
        Mockito.verify(imageService).deleteById(20L);
    }
}
