package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.persistence.BlockDao;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

@ExtendWith(MockitoExtension.class)
public class BlockServiceImplTest {

    @InjectMocks
    private BlockServiceImpl blockService;

    @Mock
    private BlockDao blockDao;

    @Mock
    private RentService rentService;

    @Test
    public void testCreateBlockWhenValidReturnsCreatedBlock() {
        // 1. Arrange
        final LocalDate from = LocalDate.of(2026, 6, 1);
        final LocalDate to   = LocalDate.of(2026, 6, 7);
        final Long productId = 42L;
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getId()).thenReturn(productId);
        final Block expected = new Block(100L, from, to, product);
        Mockito.when(blockDao.createBlock(from, to, productId)).thenReturn(expected);

        // 2. Exercise
        final Block result = blockService.createBlock(from, to, productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(100L, result.getId());
        Assertions.assertEquals(from, result.getBlockFrom());
        Assertions.assertEquals(to, result.getBlockTo());
        Assertions.assertEquals(42L, result.getProduct().getId());
    }

    @Test
    public void testCreateManualBlockWhenOverlapsExistingRentThrowsConflict() {
        // 1. Arrange
        final LocalDate from = LocalDate.now().plusDays(3);
        final LocalDate to   = LocalDate.now().plusDays(7);
        final Long productId = 42L;
        Mockito.when(rentService.hasConflictingRent(productId, from, to)).thenReturn(true);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> blockService.createManualBlock(from, to, productId));
    }

    @Test
    public void testCreateManualBlockWhenOverlapsExistingManualBlockThrowsConflict() {
        // 1. Arrange
        final LocalDate from = LocalDate.now().plusDays(3);
        final LocalDate to   = LocalDate.now().plusDays(7);
        final Long productId = 42L;
        final Product product = Mockito.mock(Product.class);
        // An existing pause whose range intersects [from, to] (starts before the new end, ends after the new start).
        final Block existingPause = new Block(7L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(9), product);
        Mockito.when(rentService.hasConflictingRent(productId, from, to)).thenReturn(false);
        Mockito.when(blockDao.findManualByProduct(productId)).thenReturn(List.of(existingPause));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> blockService.createManualBlock(from, to, productId));
    }

    @Test
    public void testCreateManualBlockWhenNoOverlapReturnsCreatedBlock() {
        // 1. Arrange
        final LocalDate from = LocalDate.now().plusDays(3);
        final LocalDate to   = LocalDate.now().plusDays(7);
        final Long productId = 42L;
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getId()).thenReturn(productId);
        final Block expected = new Block(200L, from, to, product);
        Mockito.when(rentService.hasConflictingRent(productId, from, to)).thenReturn(false);
        Mockito.when(blockDao.findManualByProduct(productId)).thenReturn(Collections.emptyList());
        Mockito.when(blockDao.createBlock(from, to, productId)).thenReturn(expected);

        // 2. Exercise
        final Block result = blockService.createManualBlock(from, to, productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(200L, result.getId());
        Assertions.assertEquals(from, result.getBlockFrom());
        Assertions.assertEquals(to, result.getBlockTo());
        Assertions.assertEquals(productId, result.getProduct().getId());
    }
}
