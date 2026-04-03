//package ar.edu.itba.paw.services;
//
//import ar.edu.itba.paw.models.Price;
//import ar.edu.itba.paw.persistence.PriceDao;
//import ar.edu.itba.paw.persistence.UserDao;
//import org.junit.jupiter.api.Assertions;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.api.extension.ExtendWith;
//import org.mockito.InjectMocks;
//import org.mockito.Mock;
//import org.mockito.Mockito;
//import org.mockito.junit.jupiter.MockitoExtension;
//
//import java.math.BigDecimal;
//import java.time.LocalDate;
//import java.util.List;
//import java.util.Optional;
//import java.util.UUID;
//
//@ExtendWith(MockitoExtension.class)
//public class PriceServiceImplTest {
//    @InjectMocks
//    private PriceServiceImpl priceService;
//
//    @Mock
//    private PriceDao priceDao;
//
//    @Test
//    public void testCreatePrice() {
//        // 1. Arrange
//        final UUID id = UUID.randomUUID();
//        final UUID productId = UUID.randomUUID();
//        final BigDecimal amount = BigDecimal.valueOf(100);
//        final LocalDate from = LocalDate.now();
//        final LocalDate to = LocalDate.now().plusMonths(1);
//        final Price price = new Price(id, productId, amount, from, to);
//        Mockito.when(priceDao.createPrice(
//                Mockito.any(UUID.class),
//                Mockito.any(BigDecimal.class),
//                Mockito.any(LocalDate.class),
//                Mockito.any(LocalDate.class)
//        )).thenReturn(price);
//
//        // 2. Exercise
//        final Price result = priceService.createPrice(productId, amount, from, to);
//
//        // 3. Assert
//        Assertions.assertNotNull(result);
//        Assertions.assertEquals(id, result.getId());
//    }
//
//    @Test
//    public void testGetPriceAtWhenExists() {
//        // 1. Arrange
//        final UUID id = UUID.randomUUID();
//        final UUID productId = UUID.randomUUID();
//        final LocalDate date = LocalDate.now();
//        final Price price = new Price(id, productId, BigDecimal.valueOf(100),
//                date.minusDays(5), date.plusDays(5));
//        Mockito.when(priceDao.getPriceAt(productId, date)).thenReturn(Optional.of(price));
//
//        // 2. Exercise
//        final Optional<Price> result = priceService.getPriceAt(productId, date);
//
//        // 3. Assert
//        Assertions.assertTrue(result.isPresent());
//        Assertions.assertEquals(id, result.get().getId());
//    }
//
//    @Test
//    public void testGetPriceAtWhenDoesNotExist() {
//        // 1. Arrange
//        Mockito.when(priceDao.getPriceAt(
//                Mockito.any(UUID.class),
//                Mockito.any(LocalDate.class)
//        )).thenReturn(Optional.empty());
//
//        // 2. Exercise
//        final Optional<Price> result = priceService.getPriceAt(UUID.randomUUID(), LocalDate.now());
//
//        // 3. Assert
//        Assertions.assertFalse(result.isPresent());
//    }
//}
