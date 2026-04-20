package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.persistence.PriceDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class PriceServiceImplTest {

    @InjectMocks
    private PriceServiceImpl priceService;

    @Mock
    private PriceDao priceDao;

    @Mock
    private ProductDao productDao;

    @BeforeEach
    public void setUp() {
        Mockito.lenient().when(productDao.findById(1L)).thenReturn(Optional.of(Mockito.mock(Product.class)));
    }

    /*

    @Test
    public void testCreatePrice() {
        // 1. Arrange
        final BigDecimal amount = BigDecimal.valueOf(100);
        final Currency currency = Currency.USD;
        final LocalDate from = LocalDate.now();
        final LocalDate to = LocalDate.now().plusMonths(1);
        final Price price = new Price(1L, 1L, amount, currency, from, to);
        Mockito.when(priceDao.createPrice(
                Mockito.anyLong(),
                Mockito.any(BigDecimal.class),
            Mockito.any(Currency.class),
                Mockito.any(LocalDate.class),
                Mockito.any(LocalDate.class)
        )).thenReturn(price);

        // 2. Exercise
        final Price result = priceService.createPrice(1L, amount, currency, from, to);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1L, result.getId());
    }

    @Test
    public void testUpdatePrice() {
        // 1. Arrange
        final BigDecimal amount = BigDecimal.valueOf(200);
        final Currency currency = Currency.ARS;
        final LocalDate today = LocalDate.now();
        final Price newPrice = new Price(2L, 1L, amount, currency, today, LocalDate.of(9999, 12, 31));
        Mockito.doNothing().when(priceDao).closeCurrentPrice(1L, today);
        Mockito.when(priceDao.createPrice(
                Mockito.eq(1L),
                Mockito.eq(amount),
                Mockito.eq(currency),
                Mockito.eq(today),
                Mockito.eq(LocalDate.of(9999, 12, 31))
        )).thenReturn(newPrice);

        // 2. Exercise
        priceService.updatePrice(1L, amount, currency);

        // 3. Assert
        Mockito.verify(priceDao).closeCurrentPrice(1L, today);
        Mockito.verify(priceDao).createPrice(1L, amount, currency, today, LocalDate.of(9999, 12, 31));
    }

    @Test
    public void testGetPriceAtWhenExists() {
        // 1. Arrange
        final LocalDate date = LocalDate.now();
        final Price price = new Price(1L, 1L, BigDecimal.valueOf(100), Currency.USD,
                date.minusDays(5), date.plusDays(5));
        Mockito.when(priceDao.getPriceAt(1L, date)).thenReturn(Optional.of(price));

        // 2. Exercise
        final Optional<Price> result = priceService.getPriceAt(1L, date);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(1L, result.get().getId());
    }

    @Test
    public void testGetPriceAtWhenDoesNotExist() {
        // 1. Arrange
        Mockito.when(priceDao.getPriceAt(
                Mockito.anyLong(),
                Mockito.any(LocalDate.class)
        )).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Price> result = priceService.getPriceAt(1L, LocalDate.now());

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testGetCurrentPriceWhenExists() {
        // 1. Arrange
        final Price price = new Price(1L, 1L, BigDecimal.valueOf(100), Currency.USD,
                LocalDate.now().minusDays(5), LocalDate.now().plusDays(5));
        Mockito.when(priceDao.getPriceAt(
                Mockito.anyLong(),
                Mockito.any(LocalDate.class)
        )).thenReturn(Optional.of(price));

        // 2. Exercise
        final Optional<Price> result = priceService.getCurrentPrice(1L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(1L, result.get().getId());
    }

    @Test
    public void testGetPriceHistoryWhenExists() {
        // 1. Arrange
        final Price price = new Price(1L, 1L, BigDecimal.valueOf(100), Currency.USD,
                LocalDate.now().minusDays(5), LocalDate.now().plusDays(5));
        Mockito.when(priceDao.findAllByProductId(1L)).thenReturn(List.of(price));

        // 2. Exercise
        final List<Price> result = priceService.getPriceHistory(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
    }

    @Test
    public void testGetPriceHistoryWhenDoesNotExist() {
        // 1. Arrange
        Mockito.when(priceDao.findAllByProductId(1L)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final List<Price> result = priceService.getPriceHistory(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }
        */
}