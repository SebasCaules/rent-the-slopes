package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.persistence.BlockDao;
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

    @Test
    public void testCreateBlockWhenValidThenReturnsCreatedBlock() {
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
    public void testFindByIdWhenBlockExistsThenReturnsBlock() {
        // 1. Arrange
        final Long id = 1L;
        final LocalDate from = LocalDate.of(2026, 6, 1);
        final LocalDate to   = LocalDate.of(2026, 6, 7);
        final Product product = Mockito.mock(Product.class);
        final Block block = new Block(id, from, to, product);
        Mockito.when(blockDao.findById(id)).thenReturn(Optional.of(block));

        // 2. Exercise
        final Optional<Block> result = blockService.findById(id);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(id, result.get().getId());
        Assertions.assertEquals(from, result.get().getBlockFrom());
    }

    @Test
    public void testFindByIdWhenBlockDoesNotExistThenReturnsEmpty() {
        // 1. Arrange
        final Long blockId = 999L;
        Mockito.when(blockDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Block> result = blockService.findById(blockId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testGetBlocksByProductWhenSomeBlocksExistThenReturnsList() {
        // 1. Arrange
        final Long productId = 42L;
        final Product product = Mockito.mock(Product.class);
        final Block b1 = new Block(1L, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 5), product);
        final Block b2 = new Block(2L, LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 7), product);
        Mockito.when(blockDao.getBlocksByProduct(productId)).thenReturn(List.of(b1, b2));

        // 2. Exercise
        final List<Block> result = blockService.getBlocksByProduct(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(1L, result.get(0).getId());
        Assertions.assertEquals(2L, result.get(1).getId());
    }

    @Test
    public void testGetBlocksByProductWhenNoBlocksThenReturnsEmptyList() {
        // 1. Arrange
        final Long productId = 42L;
        Mockito.when(blockDao.getBlocksByProduct(productId)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final List<Block> result = blockService.getBlocksByProduct(productId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }
}
