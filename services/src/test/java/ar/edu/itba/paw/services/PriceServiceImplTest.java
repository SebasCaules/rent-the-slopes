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

import java.math.BigDecimal;
import java.time.Instant;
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

    @InjectMocks
    private PriceServiceImpl priceService;

    private static Price defaultPrice(final long id, final BigDecimal amount, final LocalDate from) {
        return new Price(id, PRODUCT_ID, amount, CURRENCY, from, null, Instant.parse("2024-01-01T00:00:00Z"));
    }

    private static Price specialPrice(final long id, final BigDecimal amount,
                                      final LocalDate from, final LocalDate to,
                                      final Instant insertedAt) {
        return new Price(id, PRODUCT_ID, amount, CURRENCY, from, to, insertedAt);
    }

    // --- createPrice ---

    @Test
    public void testCreatePriceWhenValidInputThenReturnsCreatedPrice() {
        // 1. Arrange
        final BigDecimal amount = BigDecimal.valueOf(150);
        final LocalDate from = LocalDate.of(2026, 1, 1);
        final Price expected = new Price(42L, PRODUCT_ID, amount, CURRENCY, from, null,
                Instant.parse("2026-01-01T00:00:00Z"));
        Mockito.when(priceDao.createPrice(PRODUCT_ID, amount, CURRENCY, from, null))
                .thenReturn(expected);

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

    // --- findActiveSpecialPrices ---

    @Test
    public void testFindActiveSpecialPricesWhenNoDefaultPriceReturnsAllSpecials() {
        // 1. Arrange
        final List<Price> specials = Arrays.asList(
                specialPrice(2L, DISCOUNT_AMOUNT, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                        Instant.parse("2025-12-01T00:00:00Z")),
                specialPrice(3L, BigDecimal.valueOf(120), LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28),
                        Instant.parse("2025-12-01T00:00:00Z")));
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
        final Price discount = specialPrice(2L, DISCOUNT_AMOUNT, LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 31), Instant.parse("2025-12-01T00:00:00Z"));
        final Price sameAsDefault = specialPrice(3L, DEFAULT_AMOUNT, LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 2, 28), Instant.parse("2025-12-01T00:00:00Z"));
        Mockito.when(priceDao.findCurrentEffectiveSpecialPrices(PRODUCT_ID))
                .thenReturn(Arrays.asList(discount, sameAsDefault));
        Mockito.when(priceDao.findEffectiveDefaultPrice(PRODUCT_ID))
                .thenReturn(Optional.of(defaultPrice(1L, DEFAULT_AMOUNT, LocalDate.of(2025, 1, 1))));

        // 2. Exercise
        final List<Price> result = priceService.findActiveSpecialPrices(PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(Collections.singletonList(discount), result);
    }

    @Test
    public void testFindActiveSpecialPricesWhenAllMatchDefaultThenReturnsEmpty() {
        // 1. Arrange
        final List<Price> specials = Collections.singletonList(
                specialPrice(2L, DEFAULT_AMOUNT, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31),
                        Instant.parse("2025-12-01T00:00:00Z")));
        Mockito.when(priceDao.findCurrentEffectiveSpecialPrices(PRODUCT_ID)).thenReturn(specials);
        Mockito.when(priceDao.findEffectiveDefaultPrice(PRODUCT_ID))
                .thenReturn(Optional.of(defaultPrice(1L, DEFAULT_AMOUNT, LocalDate.of(2025, 1, 1))));

        // 2. Exercise
        final List<Price> result = priceService.findActiveSpecialPrices(PRODUCT_ID);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindActiveSpecialPricesWhenNoSpecialsReturnsEmpty() {
        // 1. Arrange
        Mockito.when(priceDao.findCurrentEffectiveSpecialPrices(PRODUCT_ID))
                .thenReturn(Collections.emptyList());
        Mockito.when(priceDao.findEffectiveDefaultPrice(PRODUCT_ID))
                .thenReturn(Optional.of(defaultPrice(1L, DEFAULT_AMOUNT, LocalDate.of(2025, 1, 1))));

        // 2. Exercise
        final List<Price> result = priceService.findActiveSpecialPrices(PRODUCT_ID);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // --- hasMultiplePriceSegments ---

    @Test
    public void testHasMultiplePriceSegmentsWhenFromIsNullReturnsFalse() {
        // 1. Arrange
        // 2. Exercise
        final boolean result = priceService.hasMultiplePriceSegments(PRODUCT_ID, null, LocalDate.of(2026, 1, 5));

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testHasMultiplePriceSegmentsWhenToIsNullReturnsFalse() {
        // 1. Arrange
        // 2. Exercise
        final boolean result = priceService.hasMultiplePriceSegments(PRODUCT_ID, LocalDate.of(2026, 1, 1), null);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testHasMultiplePriceSegmentsWhenToBeforeFromReturnsFalse() {
        // 1. Arrange
        final LocalDate from = LocalDate.of(2026, 1, 10);
        final LocalDate to   = LocalDate.of(2026, 1, 5);

        // 2. Exercise
        final boolean result = priceService.hasMultiplePriceSegments(PRODUCT_ID, from, to);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testHasMultiplePriceSegmentsWhenSinglePriceCoversRangeReturnsFalse() {
        // 1. Arrange — a single default price spans the whole range
        final LocalDate from = LocalDate.of(2026, 1, 1);
        final LocalDate to   = LocalDate.of(2026, 1, 10);
        Mockito.when(priceDao.findOverlappingPrices(PRODUCT_ID, from, to))
                .thenReturn(Collections.singletonList(
                        defaultPrice(1L, DEFAULT_AMOUNT, LocalDate.of(2025, 1, 1))));

        // 2. Exercise
        final boolean result = priceService.hasMultiplePriceSegments(PRODUCT_ID, from, to);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testHasMultiplePriceSegmentsWhenSpecialOverlapsPartOfRangeReturnsTrue() {
        // 1. Arrange — default for the whole range + a special covering only the first half
        final LocalDate from = LocalDate.of(2026, 1, 1);
        final LocalDate to   = LocalDate.of(2026, 1, 10);
        final Price def = defaultPrice(1L, DEFAULT_AMOUNT, LocalDate.of(2025, 1, 1));
        final Price special = specialPrice(2L, DISCOUNT_AMOUNT, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 5),
                Instant.parse("2025-12-01T00:00:00Z"));
        Mockito.when(priceDao.findOverlappingPrices(PRODUCT_ID, from, to))
                .thenReturn(Arrays.asList(def, special));

        // 2. Exercise
        final boolean result = priceService.hasMultiplePriceSegments(PRODUCT_ID, from, to);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasMultiplePriceSegmentsWhenSpecialCoversFullRangeReturnsFalse() {
        // 1. Arrange — special completely overlaps default for the whole range; only one effective segment
        final LocalDate from = LocalDate.of(2026, 1, 1);
        final LocalDate to   = LocalDate.of(2026, 1, 10);
        final Price def = defaultPrice(1L, DEFAULT_AMOUNT, LocalDate.of(2025, 1, 1));
        final Price special = specialPrice(2L, DISCOUNT_AMOUNT, LocalDate.of(2025, 12, 1), LocalDate.of(2026, 12, 31),
                Instant.parse("2025-12-01T00:00:00Z"));
        Mockito.when(priceDao.findOverlappingPrices(PRODUCT_ID, from, to))
                .thenReturn(Arrays.asList(def, special));

        // 2. Exercise
        final boolean result = priceService.hasMultiplePriceSegments(PRODUCT_ID, from, to);

        // 3. Assert
        Assertions.assertFalse(result);
    }
}
