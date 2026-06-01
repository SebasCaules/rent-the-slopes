package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.PriceDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import ar.edu.itba.paw.services.dto.ProductPriceBundle;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class PriceServiceImplTest {

    private static final Long PRODUCT_ID = 1L;
    private static final BigDecimal DEFAULT_AMOUNT = BigDecimal.valueOf(100);
    private static final BigDecimal DISCOUNT_AMOUNT = BigDecimal.valueOf(80);
    private static final Currency CURRENCY = Currency.ARS;

    @Mock
    private PriceDao priceDao;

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
        Mockito.when(priceDao.createPrice(PRODUCT_ID, amount, CURRENCY, from, null)).thenReturn(expected);

        // 2. Exercise
        final Price result = priceService.createPrice(PRODUCT_ID, amount, CURRENCY, from, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(42L, result.getId());
        Assertions.assertEquals(amount, result.getAmount());
        Assertions.assertEquals(CURRENCY, result.getCurrency());
        Assertions.assertEquals(from, result.getPriceFrom());
        Assertions.assertNull(result.getPriceTo());
    }

    // --- getEffectivePricesMap ---

    @Test
    public void testGetEffectivePricesMapWhenIdsProvidedReturnsPricePerProduct() {
        // 1. Arrange
        final LocalDate at = LocalDate.now();
        final List<Long> ids = List.of(PRODUCT_ID);
        final Price price = Mockito.mock(Price.class);
        Mockito.when(price.getProductId()).thenReturn(PRODUCT_ID);
        Mockito.when(priceDao.findEffectiveByProductIds(Mockito.anyCollection(), Mockito.eq(at)))
                .thenReturn(List.of(price));

        // 2. Exercise
        final Map<Long, Price> result = priceService.getEffectivePricesMap(ids, at);

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(price, result.get(PRODUCT_ID));
    }

    @Test
    public void testGetEffectivePricesMapWhenIdsEmptyReturnsEmptyMap() {
        // 1. Arrange
        final LocalDate at = LocalDate.now();

        // 2. Exercise
        final Map<Long, Price> result = priceService.getEffectivePricesMap(Collections.emptyList(), at);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // --- getPriceBundle ---

    @Test
    public void testGetPriceBundleWhenDefaultAndSpecialExistReturnsBundle() {
        // 1. Arrange
        final LocalDate today = LocalDate.now();
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.isSpecial()).thenReturn(false);
        Mockito.when(defaultPrice.getPriceFrom()).thenReturn(LocalDate.of(2020, 1, 1));
        Mockito.when(defaultPrice.getPriceTo()).thenReturn(null);
        final Price specialPrice = Mockito.mock(Price.class);
        Mockito.when(specialPrice.isSpecial()).thenReturn(true);
        Mockito.when(specialPrice.getPriceFrom()).thenReturn(today.minusDays(1));
        Mockito.when(specialPrice.getPriceTo()).thenReturn(today.plusDays(5));
        Mockito.when(priceDao.findAllCurrentPrices(PRODUCT_ID)).thenReturn(List.of(defaultPrice, specialPrice));

        // 2. Exercise
        final ProductPriceBundle result = priceService.getPriceBundle(PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(defaultPrice, result.getDefaultPrice());
        Assertions.assertEquals(1, result.getEffectiveSpecials().size());
        Assertions.assertEquals(specialPrice, result.getEffectiveSpecials().get(0));
    }

    @Test
    public void testGetPriceBundleWhenNoSpecialsReturnsEmptySpecials() {
        // 1. Arrange
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.isSpecial()).thenReturn(false);
        Mockito.when(defaultPrice.getPriceFrom()).thenReturn(LocalDate.of(2020, 1, 1));
        Mockito.when(defaultPrice.getPriceTo()).thenReturn(null);
        Mockito.when(priceDao.findAllCurrentPrices(PRODUCT_ID)).thenReturn(List.of(defaultPrice));

        // 2. Exercise
        final ProductPriceBundle result = priceService.getPriceBundle(PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(defaultPrice, result.getDefaultPrice());
        Assertions.assertTrue(result.getEffectiveSpecials().isEmpty());
    }

    @Test
    public void testGetPriceBundleWhenTodayInsideSpecialRangeEffectiveIsSpecial() {
        // 1. Arrange — default (priceTo == null) + special whose range covers today, both inserted in the
        // same transaction (identical insertedAt). The special must win the effective-price resolution.
        final LocalDate today = LocalDate.now();
        final Instant sameTxInsert = Instant.parse("2025-01-01T00:00:00Z");
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.isSpecial()).thenReturn(false);
        Mockito.when(defaultPrice.getPriceFrom()).thenReturn(LocalDate.of(2020, 1, 1));
        Mockito.when(defaultPrice.getPriceTo()).thenReturn(null);
        // insertedAt/id only reached if EFFECTIVE_ORDER does not short-circuit on isSpecial — keep lenient.
        Mockito.lenient().when(defaultPrice.getInsertedAt()).thenReturn(sameTxInsert);
        Mockito.lenient().when(defaultPrice.getId()).thenReturn(1L);
        final Price specialPrice = Mockito.mock(Price.class);
        Mockito.when(specialPrice.isSpecial()).thenReturn(true);
        Mockito.when(specialPrice.getPriceFrom()).thenReturn(today.minusDays(1));
        Mockito.when(specialPrice.getPriceTo()).thenReturn(today.plusDays(5));
        Mockito.when(specialPrice.getAmount()).thenReturn(DISCOUNT_AMOUNT);
        Mockito.lenient().when(specialPrice.getInsertedAt()).thenReturn(sameTxInsert);
        Mockito.lenient().when(specialPrice.getId()).thenReturn(2L);
        Mockito.when(priceDao.findAllCurrentPrices(PRODUCT_ID)).thenReturn(List.of(defaultPrice, specialPrice));

        // 2. Exercise
        final ProductPriceBundle result = priceService.getPriceBundle(PRODUCT_ID);

        // 3. Assert — effective price is the special, not the default.
        Assertions.assertEquals(specialPrice, result.getEffective());
        Assertions.assertEquals(DISCOUNT_AMOUNT, result.getEffective().getAmount());
    }

    @Test
    public void testGetPriceBundleWhenTodayOutsideSpecialRangeEffectiveIsDefault() {
        // 1. Arrange — a special whose range is entirely in the past (does not cover today); only the
        // default covers today. The special must NOT override the default outside its range.
        final LocalDate today = LocalDate.now();
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.isSpecial()).thenReturn(false);
        Mockito.when(defaultPrice.getPriceFrom()).thenReturn(LocalDate.of(2020, 1, 1));
        Mockito.when(defaultPrice.getPriceTo()).thenReturn(null);
        Mockito.when(defaultPrice.getAmount()).thenReturn(DEFAULT_AMOUNT);
        // insertedAt/id only reached if EFFECTIVE_ORDER compares two in-range candidates — keep lenient.
        Mockito.lenient().when(defaultPrice.getInsertedAt()).thenReturn(Instant.parse("2025-01-01T00:00:00Z"));
        Mockito.lenient().when(defaultPrice.getId()).thenReturn(1L);
        final Price specialPrice = Mockito.mock(Price.class);
        Mockito.when(specialPrice.isSpecial()).thenReturn(true);
        Mockito.when(specialPrice.getPriceFrom()).thenReturn(today.minusDays(20));
        Mockito.when(specialPrice.getPriceTo()).thenReturn(today.minusDays(10));
        Mockito.when(priceDao.findAllCurrentPrices(PRODUCT_ID)).thenReturn(List.of(defaultPrice, specialPrice));

        // 2. Exercise
        final ProductPriceBundle result = priceService.getPriceBundle(PRODUCT_ID);

        // 3. Assert — effective price is the default, the out-of-range special is ignored.
        Assertions.assertEquals(defaultPrice, result.getEffective());
        Assertions.assertEquals(DEFAULT_AMOUNT, result.getEffective().getAmount());
    }

}
