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

@ExtendWith(MockitoExtension.class)
public class BlockServiceImplTest {

    @InjectMocks
    private BlockServiceImpl blockService;

    @Mock
    private BlockDao blockDao;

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


}
