package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class PriceJdbcDaoTest {

    private static final String PRICES_TABLE = "prices";

    private static final long POPULATOR_PRODUCT_ID = 1L;
    private static final long NON_EXISTENT_PRODUCT_ID = 999L;
    private static final long NON_EXISTENT_PRODUCT_ID_2 = 1000L;
    private static final long NON_EXISTENT_PRODUCT_ID_3 = 1001L;
    private static final long POPULATOR_PRODUCT_MIXED_PRICES_ID = 17L;
    private static final long POPULATOR_PRODUCT_LATEST_DEFAULT_ID = 18L;
    private static final long POPULATOR_PRODUCT_WITH_SPECIAL_PRICE_ID = 17L;
    private static final long POPULATOR_PRODUCT_WITH_EXPIRED_SPECIAL_ID = 19L;
    private static final long POPULATOR_PRODUCT_DUPLICATE_SPECIALS_ID = 20L;
    private static final long POPULATOR_PRODUCT_MULTIPLE_SPECIALS_ID = 21L;
    private static final long POPULATOR_PRODUCT_OVERLAPPING_PRICES_ID = 22L;
    private static final long POPULATOR_PRODUCT_SPECIAL_CURRENT_WINS_ID = 22L;

    private static final BigDecimal DEFAULT_AMOUNT = BigDecimal.valueOf(50);
    private static final BigDecimal UPDATED_AMOUNT = BigDecimal.valueOf(100);
    private static final Currency DEFAULT_CURRENCY = Currency.ARS;
    private static final Currency UPDATED_CURRENCY = Currency.USD;

    private static final LocalDate DEFAULT_FROM = LocalDate.of(2020, 1, 1);
    private static final LocalDate POPULATOR_EXPIRED_SPECIAL_FROM = LocalDate.of(1990, 1, 1);
    private static final LocalDate POPULATOR_EXPIRED_SPECIAL_TO = LocalDate.of(2000, 1, 1);
    private static final LocalDate POPULATOR_DEFAULT_FROM = LocalDate.of(2020, 1, 1);
    private static final LocalDate POPULATOR_SPECIAL_FROM = LocalDate.of(2030, 1, 10);
    private static final LocalDate POPULATOR_SPECIAL_TO = LocalDate.of(2030, 1, 20);
    private static final LocalDate POPULATOR_SPECIAL_FROM_2 = LocalDate.of(2030, 2, 1);
    private static final LocalDate POPULATOR_SPECIAL_TO_2 = LocalDate.of(2030, 2, 10);
    private static final LocalDate POPULATOR_CURRENT_SPECIAL_FROM = LocalDate.of(2026, 1, 1);
    private static final LocalDate POPULATOR_CURRENT_SPECIAL_TO = LocalDate.of(2099, 12, 31);

    @Autowired
    private PriceDao priceDao;

    private static final String TEST_USER_NAME     = "[NAME]";
    private static final String TEST_USER_SURNAME  = "[SURNAME]";
    private static final String TEST_USER_EMAIL    = "[EMAIL]@example.com";
    private static final String TEST_USER_PASSWORD = "[PASSWORD]";
    private static final String TEST_PRODUCT_TITLE = "[TITLE]";
    private static final String TEST_PRODUCT_DESC  = "[DESCRIPTION]";
    private static final String TEST_BRAND         = "[BRAND]";
    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private String sqlDate(final LocalDate value) {
        return "DATE " + sqlString(value.toString());
    }

    private Instant sqlTimestamp(final LocalDateTime value) {
        return Timestamp.valueOf(value).toInstant();
    }

    private void assertPriceEquals(final Price expected, final Price actual) {
        Assertions.assertEquals(expected.getId(), actual.getId());
        Assertions.assertEquals(expected.getProductId(), actual.getProductId());
        Assertions.assertEquals(0, expected.getAmount().compareTo(actual.getAmount()));
        Assertions.assertEquals(expected.getCurrency(), actual.getCurrency());
        Assertions.assertEquals(expected.getPriceFrom(), actual.getPriceFrom());
        Assertions.assertEquals(expected.getPriceTo(), actual.getPriceTo());
        Assertions.assertEquals(expected.getInsertedAt(), actual.getInsertedAt());
        Assertions.assertEquals(expected.isSpecial(), actual.isSpecial());
    }

    private void assertOptionalPriceEquals(final Price expected, final Optional<Price> actual) {
        Assertions.assertTrue(actual.isPresent());
        assertPriceEquals(expected, actual.get());
    }

    private void assertPriceListEquals(final List<Price> expected, final List<Price> actual) {
        Assertions.assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            assertPriceEquals(expected.get(i), actual.get(i));
        }
    }

    private void assertPriceListByProductIdEquals(final List<Price> expected, final List<Price> actual) {
        final Map<Long, Price> expectedByProductId = expected.stream()
                .collect(Collectors.toMap(Price::getProductId, Function.identity()));
        final Map<Long, Price> actualByProductId = actual.stream()
                .collect(Collectors.toMap(Price::getProductId, Function.identity()));
        Assertions.assertEquals(expectedByProductId.keySet(), actualByProductId.keySet());
        expectedByProductId.forEach((productId, expectedPrice) ->
                assertPriceEquals(expectedPrice, actualByProductId.get(productId)));
    }

    @Test
    public void testCreatePriceWhenDefaultRangeReturnsDefaultPrice() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final LocalDate priceTo = null;

        // 2. Exercise
        final Price result = priceDao.createPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY, DEFAULT_FROM, priceTo);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(productId, result.getProductId());
        Assertions.assertEquals(0, DEFAULT_AMOUNT.compareTo(result.getAmount()));
        Assertions.assertEquals(DEFAULT_CURRENCY, result.getCurrency());
        Assertions.assertEquals(DEFAULT_FROM, result.getPriceFrom());
        Assertions.assertNull(result.getPriceTo());
        Assertions.assertFalse(result.isSpecial());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRICES_TABLE,
                "id = " + result.getId()
                        + " AND product_id = " + productId
                        + " AND amount = " + DEFAULT_AMOUNT
                        + " AND currency = " + sqlString(DEFAULT_CURRENCY.name())
                        + " AND price_from = " + sqlDate(DEFAULT_FROM)
                        + " AND price_to IS NULL"));
    }

    @Test
    public void testCreatePriceWhenSpecialRangeReturnsSpecialPrice() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final LocalDate priceFrom = LocalDate.of(2026, 5, 15);
        final LocalDate priceTo = LocalDate.of(2026, 5, 20);

        // 2. Exercise
        final Price result = priceDao.createPrice(productId, UPDATED_AMOUNT, UPDATED_CURRENCY, priceFrom, priceTo);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(productId, result.getProductId());
        Assertions.assertEquals(0, UPDATED_AMOUNT.compareTo(result.getAmount()));
        Assertions.assertEquals(UPDATED_CURRENCY, result.getCurrency());
        Assertions.assertEquals(priceFrom, result.getPriceFrom());
        Assertions.assertEquals(priceTo, result.getPriceTo());
        Assertions.assertTrue(result.isSpecial());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRICES_TABLE,
                "id = " + result.getId()
                        + " AND product_id = " + productId
                        + " AND amount = " + UPDATED_AMOUNT
                        + " AND currency = " + sqlString(UPDATED_CURRENCY.name())
                        + " AND price_from = " + sqlDate(priceFrom)
                        + " AND price_to = " + sqlDate(priceTo)));
    }

    @Test
    public void testFindByProductIdWhenProductExistsReturnsAllPrices() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_MIXED_PRICES_ID;
        final List<Price> expectedPrices = List.of(
                new Price(17L, productId, BigDecimal.valueOf(50), Currency.ARS,
                        POPULATOR_EXPIRED_SPECIAL_FROM, POPULATOR_EXPIRED_SPECIAL_TO,
                        sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0))),
                new Price(18L, productId, BigDecimal.valueOf(50), Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 1, 2, 0, 0, 0))),
                new Price(19L, productId, BigDecimal.valueOf(80), Currency.ARS,
                        POPULATOR_SPECIAL_FROM, POPULATOR_SPECIAL_TO, sqlTimestamp(LocalDateTime.of(2025, 1, 3, 0, 0, 0)))
        );

        // 2. Exercise
        final List<Price> result = priceDao.findByProductId(productId);

        // 3. Assert
        assertPriceListEquals(expectedPrices, result);
    }

    @Test
    public void testFindByProductIdWhenProductDoesNotExistReturnsEmptyList() {
        // 1. Arrange
        final Long productId = NON_EXISTENT_PRODUCT_ID;
        final List<Price> expectedPrices = List.of();

        // 2. Exercise
        final List<Price> result = priceDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(expectedPrices, result);
    }

    @Test
    public void testFindAllCurrentPricesWhenDefaultAndNonExpiredSpecialsExistReturnsAllCurrentPrices() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_MIXED_PRICES_ID;
        final List<Price> expectedPrices = List.of(
                new Price(18L, productId, BigDecimal.valueOf(50), Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 1, 2, 0, 0, 0))),
                new Price(19L, productId, BigDecimal.valueOf(80), Currency.ARS,
                        POPULATOR_SPECIAL_FROM, POPULATOR_SPECIAL_TO, sqlTimestamp(LocalDateTime.of(2025, 1, 3, 0, 0, 0)))
        );

        // 2. Exercise
        final List<Price> result = priceDao.findAllCurrentPrices(productId);

        // 3. Assert
        assertPriceListEquals(expectedPrices, result);
    }

    @Test
    public void testFindCurrentByProductIdWhenCurrentPriceExistsReturnsCurrentPrice() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final Price expectedPrice = new Price(1L, productId, BigDecimal.valueOf(100), Currency.ARS,
                POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0)));

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        assertOptionalPriceEquals(expectedPrice, result);
    }

    @Test
    public void testFindCurrentByProductIdWhenOverlappingRowsReturnsMostRecentInsertedAt() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_LATEST_DEFAULT_ID;
        final Price expectedPrice = new Price(21L, productId, BigDecimal.valueOf(100), Currency.ARS,
                POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 6, 1, 0, 0, 0)));

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        assertOptionalPriceEquals(expectedPrice, result);
    }

    @Test
    public void testFindCurrentByProductIdWhenSpecialAndDefaultOverlapThenReturnsSpecial() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_SPECIAL_CURRENT_WINS_ID;
        final Price expectedPrice = new Price(31L, productId, BigDecimal.valueOf(80), Currency.ARS,
                POPULATOR_CURRENT_SPECIAL_FROM, POPULATOR_CURRENT_SPECIAL_TO,
                sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0)));

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        assertOptionalPriceEquals(expectedPrice, result);
    }

    @Test
    public void testFindCurrentByProductIdWhenProductDoesNotExistReturnsEmptyOptional() {
        // 1. Arrange
        final Long productId = NON_EXISTENT_PRODUCT_ID;
        final Optional<Price> expectedPrice = Optional.empty();

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(expectedPrice, result);
    }

    @Test
    public void testFindCurrentByProductIdWhenSpecialPriceIsExpiredReturnsDefault() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITH_EXPIRED_SPECIAL_ID;
        final Price expectedPrice = new Price(23L, productId, BigDecimal.valueOf(50), Currency.ARS,
                POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2024, 1, 1, 0, 0, 0)));

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        assertOptionalPriceEquals(expectedPrice, result);
    }

    @Test
    public void testFindCurrentByProductIdsWhenMultipleProductsExistReturnsAllCurrentPrices() {
        // 1. Arrange
        final List<Long> productIds = List.of(POPULATOR_PRODUCT_ID, POPULATOR_PRODUCT_MIXED_PRICES_ID);
        final List<Price> expectedPrices = List.of(
                new Price(1L, POPULATOR_PRODUCT_ID, BigDecimal.valueOf(100), Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0))),
                new Price(18L, POPULATOR_PRODUCT_MIXED_PRICES_ID, BigDecimal.valueOf(50), Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 1, 2, 0, 0, 0)))
        );

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(productIds);

        // 3. Assert
        assertPriceListByProductIdEquals(expectedPrices, result);
    }

    @Test
    public void testFindCurrentByProductIdsWhenOnlySubsetExistsReturnsOnlyCurrentPrices() {
        // 1. Arrange
        final List<Long> productIds = List.of(POPULATOR_PRODUCT_ID, NON_EXISTENT_PRODUCT_ID);
        final List<Price> expectedPrices = List.of(
                new Price(1L, POPULATOR_PRODUCT_ID, BigDecimal.valueOf(100), Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0)))
        );

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(productIds);

        // 3. Assert
        assertPriceListByProductIdEquals(expectedPrices, result);
    }

    @Test
    public void testFindCurrentByProductIdsWhenEmptyCollectionReturnsEmptyList() {
        // 1. Arrange
        final Collection<Long> productIds = Collections.emptyList();
        final List<Price> expectedPrices = List.of();

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(expectedPrices, result);
    }

    @Test
    public void testFindCurrentByProductIdsWhenNullCollectionReturnsEmptyList() {
        // 1. Arrange
        final Collection<Long> productIds = null;
        final List<Price> expectedPrices = List.of();

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(expectedPrices, result);
    }

    @Test
    public void testFindCurrentByProductIdsWhenNoneMatchReturnsEmptyList() {
        // 1. Arrange
        final Long productId = NON_EXISTENT_PRODUCT_ID;
        final Long productId2 = NON_EXISTENT_PRODUCT_ID_2;
        final Long productId3 = NON_EXISTENT_PRODUCT_ID_3;
        final List<Long> productIds = List.of(productId, productId2, productId3);
        final List<Price> expectedPrices = List.of();

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(expectedPrices, result);
    }

    @Test
    public void testFindEffectiveDefaultPriceWhenExistsReturnsPrice() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final Price expectedPrice = new Price(1L, productId, BigDecimal.valueOf(100), Currency.ARS,
                POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0)));

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        assertOptionalPriceEquals(expectedPrice, result);
    }

    @Test
    public void testFindEffectiveDefaultPriceWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final Long productId = NON_EXISTENT_PRODUCT_ID;
        final Optional<Price> expectedPrice = Optional.empty();

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        Assertions.assertEquals(expectedPrice, result);
    }

    @Test
    public void testFindEffectiveDefaultPriceWhenSpecialExistsReturnsDefault() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITH_SPECIAL_PRICE_ID;
        final Price expectedPrice = new Price(18L, productId, BigDecimal.valueOf(50), Currency.ARS,
                POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 1, 2, 0, 0, 0)));

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        assertOptionalPriceEquals(expectedPrice, result);
    }

    @Test
    public void testFindEffectiveDefaultPriceWhenMultipleDefaultsReturnsLatest() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_LATEST_DEFAULT_ID;
        final Price expectedPrice = new Price(21L, productId, BigDecimal.valueOf(100), Currency.ARS,
                POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 6, 1, 0, 0, 0)));

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        assertOptionalPriceEquals(expectedPrice, result);
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenNoneReturnsEmptyList() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final List<Price> expectedPrices = List.of();

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        Assertions.assertEquals(expectedPrices, result);
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenExpiredReturnsEmptyList() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITH_EXPIRED_SPECIAL_ID;
        final List<Price> expectedPrices = List.of();

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        Assertions.assertEquals(expectedPrices, result);
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenCurrentExistsReturnsListOfPrices() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITH_SPECIAL_PRICE_ID;
        final List<Price> expectedPrices = List.of(
                new Price(19L, productId, BigDecimal.valueOf(80), Currency.ARS,
                        POPULATOR_SPECIAL_FROM, POPULATOR_SPECIAL_TO,
                        sqlTimestamp(LocalDateTime.of(2025, 1, 3, 0, 0, 0)))
        );

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        assertPriceListEquals(expectedPrices, result);
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenDuplicateRangeReturnsLatest() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_DUPLICATE_SPECIALS_ID;
        final List<Price> expectedPrices = List.of(
                new Price(26L, productId, BigDecimal.valueOf(120), Currency.ARS,
                        POPULATOR_SPECIAL_FROM, POPULATOR_SPECIAL_TO,
                        sqlTimestamp(LocalDateTime.of(2025, 6, 1, 0, 0, 0)))
        );

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        assertPriceListEquals(expectedPrices, result);
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenMultipleDistinctRangesReturnsListOfPrices() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_MULTIPLE_SPECIALS_ID;
        final List<Price> expectedPrices = List.of(
                new Price(28L, productId, BigDecimal.valueOf(80), Currency.ARS,
                        POPULATOR_SPECIAL_FROM, POPULATOR_SPECIAL_TO,
                        sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0))),
                new Price(29L, productId, BigDecimal.valueOf(120), Currency.ARS,
                        POPULATOR_SPECIAL_FROM_2, POPULATOR_SPECIAL_TO_2,
                        sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0)))
        );

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        assertPriceListEquals(expectedPrices, result);
    }

    @Test
    public void testFindOverlappingPricesWhenRowsTouchRangeReturnsListOfPrices() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_OVERLAPPING_PRICES_ID;
        final LocalDate startDate = LocalDate.of(2026, 5, 10);
        final LocalDate endDate = LocalDate.of(2026, 5, 22);
        final List<Price> expectedPrices = List.of(
                new Price(30L, productId, BigDecimal.valueOf(50), Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0))),
                new Price(31L, productId, BigDecimal.valueOf(80), Currency.ARS,
                        POPULATOR_CURRENT_SPECIAL_FROM, POPULATOR_CURRENT_SPECIAL_TO,
                        sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0)))
        );

        // 2. Exercise
        final List<Price> result = priceDao.findOverlappingPrices(productId, startDate, endDate);

        // 3. Assert
        assertPriceListEquals(expectedPrices, result);
    }
}
