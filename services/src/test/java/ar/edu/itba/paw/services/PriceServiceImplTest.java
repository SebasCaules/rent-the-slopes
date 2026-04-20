package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.exception.InvalidPriceException;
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
    public void testCreatePriceWhenProductDoesNotExistThenThrows() {
        final LocalDate from = LocalDate.now();
        final LocalDate to = LocalDate.now().plusMonths(1);
        Mockito.when(productDao.findById(1L)).thenReturn(Optional.empty());

        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(1L, BigDecimal.valueOf(100), Currency.USD, from, to)
        );

        Mockito.verify(priceDao, Mockito.never()).createPrice(
                Mockito.anyLong(),
                Mockito.any(),
                Mockito.any(),
                Mockito.any(),
                Mockito.any()
        );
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
    public void testCreatePriceWhenProductIdIsNullThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(null, BigDecimal.valueOf(100), Currency.USD, LocalDate.now(), LocalDate.now().plusDays(1))
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testCreatePriceWhenProductIdIsZeroThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(0L, BigDecimal.valueOf(100), Currency.USD, LocalDate.now(), LocalDate.now().plusDays(1))
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testCreatePriceWhenProductIdIsNegativeThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(-1L, BigDecimal.valueOf(100), Currency.USD, LocalDate.now(), LocalDate.now().plusDays(1))
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testCreatePriceWhenAmountIsNullThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(1L, null, Currency.USD, LocalDate.now(), LocalDate.now().plusDays(1))
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testCreatePriceWhenAmountIsZeroThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(1L, BigDecimal.ZERO, Currency.USD, LocalDate.now(), LocalDate.now().plusDays(1))
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testCreatePriceWhenAmountIsGreaterThanZeroButLessThanMinimumThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(1L, BigDecimal.valueOf(0.005), Currency.USD, LocalDate.now(), LocalDate.now().plusDays(1))
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testCreatePriceWhenAmountIsNegativeThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(1L, BigDecimal.valueOf(-1), Currency.USD, LocalDate.now(), LocalDate.now().plusDays(1))
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testCreatePriceWhenCurrencyIsNullThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(1L, BigDecimal.valueOf(100), null, LocalDate.now(), LocalDate.now().plusDays(1))
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testCreatePriceWhenFromIsNullThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(1L, BigDecimal.valueOf(100), Currency.USD, null, LocalDate.now().plusDays(1))
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testCreatePriceWhenToIsNullThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(1L, BigDecimal.valueOf(100), Currency.USD, LocalDate.now(), null)
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testCreatePriceWhenFromIsAfterToThenThrows() {
        final LocalDate from = LocalDate.now().plusDays(2);
        final LocalDate to = LocalDate.now().plusDays(1);

        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.createPrice(1L, BigDecimal.valueOf(100), Currency.USD, from, to)
        );

        Mockito.verifyNoInteractions(priceDao);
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
    public void testGetPriceAtWhenProductIdIsNullThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.getPriceAt(null, LocalDate.now())
        );

        Mockito.verifyNoInteractions(priceDao); // no usar mockitoverify ni spy. Solo la excepcion eso lo testeo en el dao
    }

    @Test
    public void testGetPriceAtWhenProductIdIsZeroThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.getPriceAt(0L, LocalDate.now())
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testGetPriceAtWhenProductIdIsNegativeThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.getPriceAt(-1L, LocalDate.now())
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testGetPriceAtWhenDateIsNullThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.getPriceAt(1L, null)
        );

        Mockito.verifyNoInteractions(priceDao);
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
    public void testGetCurrentPriceWhenProductIdIsNullThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.getCurrentPrice(null)
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testGetCurrentPriceWhenProductIdIsZeroThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.getCurrentPrice(0L)
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testGetCurrentPriceWhenProductIdIsNegativeThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.getCurrentPrice(-1L)
        );

        Mockito.verifyNoInteractions(priceDao);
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
    public void testGetPriceHistoryWhenProductIdIsNullThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.getPriceHistory(null)
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testGetPriceHistoryWhenProductIdIsZeroThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.getPriceHistory(0L)
        );

        Mockito.verifyNoInteractions(priceDao);
    }

    @Test
    public void testGetPriceHistoryWhenProductIdIsNegativeThenThrows() {
        Assertions.assertThrows(InvalidPriceException.class, () ->
                priceService.getPriceHistory(-1L)
        );

        Mockito.verifyNoInteractions(priceDao);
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
}