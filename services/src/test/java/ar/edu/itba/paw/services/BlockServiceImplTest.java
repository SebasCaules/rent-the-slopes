//package ar.edu.itba.paw.services;
//
//import ar.edu.itba.paw.models.Block;
//import ar.edu.itba.paw.persistence.BlockDao;
//import org.junit.jupiter.api.Assertions;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.api.extension.ExtendWith;
//import org.mockito.InjectMocks;
//import org.mockito.Mock;
//import org.mockito.Mockito;
//import org.mockito.junit.jupiter.MockitoExtension;
//
//import javax.swing.text.html.Option;
//import java.time.LocalDate;
//import java.util.Optional;
//import java.util.UUID;
//
//@ExtendWith(MockitoExtension.class)
//public class BlockServiceImplTest {
//
//    @InjectMocks
//    private BlockServiceImpl blockService;
//
//    @Mock
//    private BlockDao blockDao;
//
//    @Test
//    public void testFindByIdWhenBlockExists() {
//        // 1. Arrange
//        final UUID id = UUID.randomUUID();
//        final LocalDate localDate = LocalDate.now();
//        final Block block = new Block(id, localDate.minusDays(5), localDate.plusDays(5), UUID.randomUUID());
//        Mockito.when(blockDao.findById(id)).thenReturn(Optional.of(block));
//
//        // 2. Exercise
//        final Optional<Block> result = blockService.findById(id);
//
//        // 3. Assert
//
//        Assertions.assertTrue(result.isPresent());
//        Assertions.assertEquals(id, result.get().getId());
//    }
//
//    @Test
//    public void testFindByIdWhenBlockDoesNotExist() {
//        // 1. Arrenge
//        Mockito.when(blockDao.findById(Mockito.any(UUID.class))).thenReturn(Optional.empty());
//
//        // 2. Exercise
//        Optional<Block> result = blockService.findById(UUID.randomUUID());
//
//        // 3. Assert
//        Assertions.assertFalse(result.isPresent());
//    }
//
//    @Test
//    public void testCreateBlockWhenBlockDoesNotExist() {
//        // 1. Arrange
//        final UUID id = UUID.randomUUID();
//        final LocalDate localDate = LocalDate.now();
//        final Block block = new Block(id,localDate.minusDays(5), localDate.plusDays(5), UUID.randomUUID());
//        Mockito.when(blockDao.createBlock(Mockito.any(LocalDate.class), Mockito.any(LocalDate.class), Mockito.any(UUID.class))).thenReturn(block);
//
//        // 2. Exercise
//        final Block result = blockService.createBlock(localDate.minusDays(5), localDate.plusDays(5), UUID.randomUUID());
//
//        // 3. Assert
//        Assertions.assertNotNull(result);
//        Assertions.assertEquals(id, result.getId());
//    }
//}
