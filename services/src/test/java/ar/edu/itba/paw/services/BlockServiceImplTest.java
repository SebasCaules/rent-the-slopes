package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.BlockedDateRange;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.BlockDao;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.InvalidBlockDateException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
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
import java.util.Optional;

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
    public void testCreateManualBlockWhenPastDateThrowsInvalidBlockDateException() {
        // 1. Arrange
        final LocalDate from = LocalDate.now().minusDays(1);
        final LocalDate to = LocalDate.now().plusDays(5);
        final Long productId = 42L;

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidBlockDateException.class,
                () -> blockService.createManualBlock(from, to, productId));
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
        Mockito.when(rentService.findRentedBlockIdsByProduct(productId)).thenReturn(Collections.emptyList());
        Mockito.when(blockDao.findManualByProduct(Mockito.eq(productId), Mockito.anyCollection()))
                .thenReturn(List.of(existingPause));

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
        Mockito.when(rentService.findRentedBlockIdsByProduct(productId)).thenReturn(Collections.emptyList());
        Mockito.when(blockDao.findManualByProduct(Mockito.eq(productId), Mockito.anyCollection()))
                .thenReturn(Collections.emptyList());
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

    @Test
    public void testDeleteManualBlockWhenBlockExistsAndBelongsToProductDoesNotThrow() {
        // 1. Arrange
        final Long productId = 42L;
        final Long blockId = 100L;
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getId()).thenReturn(productId);
        final Block block = new Block(blockId, LocalDate.now().plusDays(1), LocalDate.now().plusDays(7), product);
        Mockito.when(blockDao.findById(blockId)).thenReturn(Optional.of(block));

        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() -> blockService.deleteManualBlock(productId, blockId));
    }

    @Test
    public void testDeleteManualBlockWhenBlockNotFoundThrowsResourceNotFoundException() {
        // 1. Arrange
        final Long productId = 42L;
        final Long blockId = 999L;
        Mockito.when(blockDao.findById(blockId)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> blockService.deleteManualBlock(productId, blockId));
    }

    @Test
    public void testDeleteManualBlockWhenBlockBelongsToDifferentProductThrowsResourceNotFoundException() {
        // 1. Arrange
        final Long productId = 42L;
        final Long otherProductId = 99L;
        final Long blockId = 100L;
        final Product otherProduct = Mockito.mock(Product.class);
        Mockito.when(otherProduct.getId()).thenReturn(otherProductId);
        final Block block = new Block(blockId, LocalDate.now().plusDays(1), LocalDate.now().plusDays(7), otherProduct);
        Mockito.when(blockDao.findById(blockId)).thenReturn(Optional.of(block));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> blockService.deleteManualBlock(productId, blockId));
    }

    @Test
    public void testGetBlockedDateRangesWhenRentAndManualBlocksExistReturnsAllRangesRentFirst() {
        // 1. Arrange
        final Long productId = 42L;
        final Product product = Mockito.mock(Product.class);
        final List<Long> rentedBlockIds = List.of(10L, 11L);
        final LocalDate rentFrom = LocalDate.of(2026, 6, 1);
        final LocalDate rentTo   = LocalDate.of(2026, 6, 5);
        final LocalDate manualFrom = LocalDate.of(2026, 7, 10);
        final LocalDate manualTo   = LocalDate.of(2026, 7, 12);
        final Block rentBlock   = new Block(10L, rentFrom, rentTo, product);
        final Block manualBlock = new Block(20L, manualFrom, manualTo, product);
        Mockito.when(rentService.findRentedBlockIdsByProduct(productId)).thenReturn(rentedBlockIds);
        Mockito.when(rentService.findBlocksByProductAndStatuses(
                Mockito.eq(productId), Mockito.eq(RentStatus.occupyingDateStatuses())))
                .thenReturn(List.of(rentBlock));
        Mockito.when(blockDao.findManualByProduct(productId, rentedBlockIds))
                .thenReturn(List.of(manualBlock));

        // 2. Exercise
        final List<BlockedDateRange> result = blockService.getBlockedDateRanges(productId);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(rentFrom, result.get(0).getFrom());
        Assertions.assertEquals(rentTo, result.get(0).getTo());
        Assertions.assertEquals(manualFrom, result.get(1).getFrom());
        Assertions.assertEquals(manualTo, result.get(1).getTo());
    }

    @Test
    public void testGetBlockedDateRangesWhenNoBlocksReturnsEmptyList() {
        // 1. Arrange
        final Long productId = 42L;
        final List<Long> rentedBlockIds = Collections.emptyList();
        Mockito.when(rentService.findRentedBlockIdsByProduct(productId)).thenReturn(rentedBlockIds);
        Mockito.when(rentService.findBlocksByProductAndStatuses(
                Mockito.eq(productId), Mockito.eq(RentStatus.occupyingDateStatuses())))
                .thenReturn(Collections.emptyList());
        Mockito.when(blockDao.findManualByProduct(productId, rentedBlockIds))
                .thenReturn(Collections.emptyList());

        // 2. Exercise
        final List<BlockedDateRange> result = blockService.getBlockedDateRanges(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindPauseBlocksByProductWhenPausesExistReturnsPauseBlocks() {
        // 1. Arrange
        final Long productId = 42L;
        final Product product = Mockito.mock(Product.class);
        final List<Long> rentedBlockIds = List.of(10L, 11L);
        final LocalDate firstFrom  = LocalDate.of(2026, 7, 10);
        final LocalDate firstTo    = LocalDate.of(2026, 7, 12);
        final LocalDate secondFrom = LocalDate.of(2026, 8, 1);
        final LocalDate secondTo   = LocalDate.of(2026, 8, 3);
        final Block firstPause  = new Block(20L, firstFrom, firstTo, product);
        final Block secondPause = new Block(21L, secondFrom, secondTo, product);
        final List<Block> expected = List.of(firstPause, secondPause);
        Mockito.when(rentService.findRentedBlockIdsByProduct(productId)).thenReturn(rentedBlockIds);
        Mockito.when(blockDao.findPauseBlocksByProduct(productId, rentedBlockIds)).thenReturn(expected);

        // 2. Exercise
        final List<Block> result = blockService.findPauseBlocksByProduct(productId);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testFindPauseBlocksByProductWhenNoPausesReturnsEmptyList() {
        // 1. Arrange
        final Long productId = 42L;
        final List<Long> rentedBlockIds = Collections.emptyList();
        Mockito.when(rentService.findRentedBlockIdsByProduct(productId)).thenReturn(rentedBlockIds);
        Mockito.when(blockDao.findPauseBlocksByProduct(productId, rentedBlockIds))
                .thenReturn(Collections.emptyList());

        // 2. Exercise
        final List<Block> result = blockService.findPauseBlocksByProduct(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindManualBlockedRangesByProductWhenManualBlocksExistReturnsMappedRangesInOrder() {
        // 1. Arrange
        final Long productId = 42L;
        final Product product = Mockito.mock(Product.class);
        final List<Long> rentedBlockIds = List.of(10L, 11L);
        final LocalDate firstFrom  = LocalDate.of(2026, 7, 10);
        final LocalDate firstTo    = LocalDate.of(2026, 7, 12);
        final LocalDate secondFrom = LocalDate.of(2026, 8, 1);
        final LocalDate secondTo   = LocalDate.of(2026, 8, 3);
        final Block firstPause  = new Block(20L, firstFrom, firstTo, product);
        final Block secondPause = new Block(21L, secondFrom, secondTo, product);
        Mockito.when(rentService.findRentedBlockIdsByProduct(productId)).thenReturn(rentedBlockIds);
        Mockito.when(blockDao.findManualByProduct(productId, rentedBlockIds))
                .thenReturn(List.of(firstPause, secondPause));

        // 2. Exercise
        final List<BlockedDateRange> result = blockService.findManualBlockedRangesByProduct(productId);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(firstFrom, result.get(0).getFrom());
        Assertions.assertEquals(firstTo, result.get(0).getTo());
        Assertions.assertEquals(secondFrom, result.get(1).getFrom());
        Assertions.assertEquals(secondTo, result.get(1).getTo());
    }

    @Test
    public void testFindManualBlockedRangesByProductWhenNoManualBlocksReturnsEmptyList() {
        // 1. Arrange
        final Long productId = 42L;
        final List<Long> rentedBlockIds = Collections.emptyList();
        Mockito.when(rentService.findRentedBlockIdsByProduct(productId)).thenReturn(rentedBlockIds);
        Mockito.when(blockDao.findManualByProduct(productId, rentedBlockIds))
                .thenReturn(Collections.emptyList());

        // 2. Exercise
        final List<BlockedDateRange> result = blockService.findManualBlockedRangesByProduct(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }
}
