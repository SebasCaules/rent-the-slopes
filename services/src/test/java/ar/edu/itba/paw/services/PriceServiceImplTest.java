package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.PriceDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class PriceServiceImplTest {

    private static final Long PRODUCT_ID = 1L;
    private static final BigDecimal DEFAULT_AMOUNT = BigDecimal.valueOf(100);
    private static final BigDecimal DISCOUNT_AMOUNT = BigDecimal.valueOf(80);
    private static final Currency CURRENCY = Currency.ARS;

    @Mock
    private PriceDao priceDao;

    @Mock
    private Product product;

    @InjectMocks
    private PriceServiceImpl priceService;

    // --- createPrice ---

    @Test
    public void testCreatePriceWhenValidInputThenReturnsCreatedPrice() {
        // 1. Arrange
        final BigDecimal amount = BigDecimal.valueOf(150);
        final LocalDate from = LocalDate.of(2026, 1, 1);
        final Price expected = Mockito.mock(Price.class);
        Mockito.when(expected.getId()).thenReturn(42L);
        Mockito.when(expected.getAmount()).thenReturn(amount);
        Mockito.when(expected.getCurrency()).thenReturn(CURRENCY);
        Mockito.when(expected.getPriceFrom()).thenReturn(from);
        Mockito.when(priceDao.createPrice(product, amount, CURRENCY, from, null)).thenReturn(expected);

        // 2. Exercise
        final Price result = priceService.createPrice(product, amount, CURRENCY, from, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(42L, result.getId());
        Assertions.assertEquals(amount, result.getAmount());
        Assertions.assertEquals(CURRENCY, result.getCurrency());
        Assertions.assertEquals(from, result.getPriceFrom());
        Assertions.assertNull(result.getPriceTo());
    }

    // --- findActiveSpecialPrices ---

    @Test
    public void testFindActiveSpecialPricesWhenNoDefaultPriceReturnsAllSpecials() {
        // 1. Arrange — no default price → service returns specials untouched, doesn't read their fields
        final List<Price> specials = Arrays.asList(Mockito.mock(Price.class), Mockito.mock(Price.class));
        Mockito.when(priceDao.findCurrentEffectiveSpecialPrices(PRODUCT_ID)).thenReturn(specials);
        Mockito.when(priceDao.findEffectiveDefaultPrice(PRODUCT_ID)).thenReturn(Optional.empty());

        // 2. Exercise
        final List<Price> result = priceService.findActiveSpecialPrices(PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(specials, result);
    }

    @Test
    public void testFindActiveSpecialPricesWhenSpecialMatchesDefaultThenReturnsFilteredSpecials() {
        // 1. Arrange — special at the same amount as default is not "active" (provides no discount)
        final Price discount = Mockito.mock(Price.class);
        Mockito.when(discount.getAmount()).thenReturn(DISCOUNT_AMOUNT);
        final Price sameAsDefault = Mockito.mock(Price.class);
        Mockito.when(sameAsDefault.getAmount()).thenReturn(DEFAULT_AMOUNT);
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getAmount()).thenReturn(DEFAULT_AMOUNT);
        Mockito.when(priceDao.findCurrentEffectiveSpecialPrices(PRODUCT_ID))
                .thenReturn(Arrays.asList(discount, sameAsDefault));
        Mockito.when(priceDao.findEffectiveDefaultPrice(PRODUCT_ID)).thenReturn(Optional.of(defaultPrice));

        // 2. Exercise
        final List<Price> result = priceService.findActiveSpecialPrices(PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(Collections.singletonList(discount), result);
    }

    @Test
    public void testFindActiveSpecialPricesWhenAllMatchDefaultThenReturnsEmpty() {
        // 1. Arrange
        final Price special = Mockito.mock(Price.class);
        Mockito.when(special.getAmount()).thenReturn(DEFAULT_AMOUNT);
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getAmount()).thenReturn(DEFAULT_AMOUNT);
        Mockito.when(priceDao.findCurrentEffectiveSpecialPrices(PRODUCT_ID))
                .thenReturn(Collections.singletonList(special));
        Mockito.when(priceDao.findEffectiveDefaultPrice(PRODUCT_ID)).thenReturn(Optional.of(defaultPrice));

        // 2. Exercise
        final List<Price> result = priceService.findActiveSpecialPrices(PRODUCT_ID);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindActiveSpecialPricesWhenNoSpecialsReturnsEmpty() {
        // 1. Arrange
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.lenient().when(defaultPrice.getAmount()).thenReturn(DEFAULT_AMOUNT);
        Mockito.when(priceDao.findCurrentEffectiveSpecialPrices(PRODUCT_ID))
                .thenReturn(Collections.emptyList());
        Mockito.when(priceDao.findEffectiveDefaultPrice(PRODUCT_ID)).thenReturn(Optional.of(defaultPrice));

        // 2. Exercise
        final List<Price> result = priceService.findActiveSpecialPrices(PRODUCT_ID);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

}
