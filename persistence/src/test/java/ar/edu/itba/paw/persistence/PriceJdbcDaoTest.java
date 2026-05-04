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
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class PriceJdbcDaoTest {

    private static final String PRICES_TABLE = "prices";

    private static final long POPULATOR_PRODUCT_ID = 1L;
    private static final long NON_EXISTENT_PRODUCT_ID = 999L;
    private static final long POPULATOR_PRODUCT_MIXED_PRICES_ID = 17L;
    private static final long POPULATOR_PRODUCT_LATEST_DEFAULT_ID = 18L;
    private static final long POPULATOR_PRODUCT_WITH_SPECIAL_PRICE_ID = 17L;
    private static final long POPULATOR_PRODUCT_WITH_EXPIRED_SPECIAL_ID = 19L;
    private static final long POPULATOR_PRODUCT_DUPLICATE_SPECIALS_ID = 20L;
    private static final long POPULATOR_PRODUCT_MULTIPLE_SPECIALS_ID = 21L;
    private static final long POPULATOR_PRODUCT_OVERLAPPING_PRICES_ID = 22L;
    private static final long POPULATOR_PRODUCT_SPECIAL_CURRENT_WINS_ID = 22L;

    private static final BigDecimal POPULATOR_PRICE_AMOUNT = BigDecimal.valueOf(100);
    private static final Currency POPULATOR_PRICE_CURRENCY = Currency.ARS;

    private static final BigDecimal DEFAULT_AMOUNT = BigDecimal.valueOf(50);
    private static final BigDecimal UPDATED_AMOUNT = BigDecimal.valueOf(100);
    private static final BigDecimal SPECIAL_AMOUNT = BigDecimal.valueOf(80);
    private static final BigDecimal SPECIAL_AMOUNT_2 = BigDecimal.valueOf(120);
    private static final Currency DEFAULT_CURRENCY = Currency.ARS;
    private static final Currency UPDATED_CURRENCY = Currency.USD;

    private static final LocalDate DEFAULT_FROM = LocalDate.of(2020, 1, 1);
    private static final LocalDate SPECIAL_FROM = LocalDate.of(2030, 1, 10);
    private static final LocalDate SPECIAL_TO = LocalDate.of(2030, 1, 20);
    private static final LocalDate SPECIAL_FROM_2 = LocalDate.of(2030, 2, 1);

    @Autowired
    private PriceDao priceDao;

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

    @Test
    public void testCreatePriceWhenDefaultRange() {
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
    public void testCreatePriceWhenSpecialRange() {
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
    public void testFindByProductIdWhenExists() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_MIXED_PRICES_ID;
        final List<Price> expectedPrices = List.of(
                new Price(17L, productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                        LocalDate.of(1990, 1, 1), LocalDate.of(2000, 1, 1),
                        sqlTimestamp(LocalDateTime.of(2025, 1, 1, 0, 0, 0))),
                new Price(18L, productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                        DEFAULT_FROM, null, sqlTimestamp(LocalDateTime.of(2025, 1, 2, 0, 0, 0))),
                new Price(19L, productId, SPECIAL_AMOUNT, DEFAULT_CURRENCY,
                        SPECIAL_FROM, SPECIAL_TO, sqlTimestamp(LocalDateTime.of(2025, 1, 3, 0, 0, 0)))
        );

        // 2. Exercise
        final List<Price> result = priceDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(expectedPrices.size(), result.size());
        for (int i = 0; i < expectedPrices.size(); i++) {
            assertPriceEquals(expectedPrices.get(i), result.get(i));
        }
    }

    @Test
    public void testFindByProductIdWhenNotExists() {
        // 1. Arrange
        final Long productId = NON_EXISTENT_PRODUCT_ID;

        // 2. Exercise
        final List<Price> result = priceDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindAllCurrentPricesWhenDefaultAndNonExpiredSpecialsExist() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_MIXED_PRICES_ID;

        // 2. Exercise
        final List<Price> result = priceDao.findAllCurrentPrices(productId);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        Assertions.assertTrue(result.stream().anyMatch(price -> price.getPriceTo() == null));
        Assertions.assertTrue(result.stream().anyMatch(price -> SPECIAL_TO.equals(price.getPriceTo())));
    }

    @Test
    public void testFindCurrentByProductIdWhenCurrentPriceExists() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(productId, result.get().getProductId());
        Assertions.assertEquals(0, POPULATOR_PRICE_AMOUNT.compareTo(result.get().getAmount()));
        Assertions.assertEquals(POPULATOR_PRICE_CURRENCY, result.get().getCurrency());
        Assertions.assertFalse(result.get().isSpecial());
    }

    @Test
    public void testFindCurrentByProductIdWhenOverlappingRowsReturnsMostRecentInsertedAt() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_LATEST_DEFAULT_ID;

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, UPDATED_AMOUNT.compareTo(result.get().getAmount()));
    }

    @Test
    public void testFindCurrentByProductIdWhenSpecialAndDefaultOverlapThenReturnsSpecial() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_SPECIAL_CURRENT_WINS_ID;

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, SPECIAL_AMOUNT.compareTo(result.get().getAmount()));
        Assertions.assertTrue(result.get().isSpecial());
    }

    @Test
    public void testFindCurrentByProductIdWhenNotExists() {
        // 1. Arrange
        final Long productId = NON_EXISTENT_PRODUCT_ID;

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindCurrentByProductIdWhenSpecialPriceIsExpiredReturnsDefault() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITH_EXPIRED_SPECIAL_ID;

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, DEFAULT_AMOUNT.compareTo(result.get().getAmount()));
        Assertions.assertFalse(result.get().isSpecial());
    }

    @Test
    public void testFindCurrentByProductIdsWhenMultipleProductsExist() {
        // 1. Arrange
        final List<Long> productIds = List.of(POPULATOR_PRODUCT_ID, POPULATOR_PRODUCT_MIXED_PRICES_ID);

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        Assertions.assertTrue(result.stream().anyMatch(price -> price.getProductId().equals(POPULATOR_PRODUCT_ID)));
        Assertions.assertTrue(result.stream().anyMatch(price -> price.getProductId().equals(POPULATOR_PRODUCT_MIXED_PRICES_ID)));
    }

    @Test
    public void testFindCurrentByProductIdsWhenOnlySubsetExists() {
        // 1. Arrange
        final List<Long> productIds = List.of(POPULATOR_PRODUCT_ID, NON_EXISTENT_PRODUCT_ID);

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(POPULATOR_PRODUCT_ID, result.get(0).getProductId());
    }

    @Test
    public void testFindCurrentByProductIdsWhenEmptyCollection() {
        // 1. Arrange
        final Collection<Long> productIds = Collections.emptyList();

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindCurrentByProductIdsWhenNullCollection() {
        // 1. Arrange
        final Collection<Long> productIds = null;

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindCurrentByProductIdsWhenNoneMatch() {
        // 1. Arrange
        final Long productId = NON_EXISTENT_PRODUCT_ID;

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(List.of(productId));

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindEffectiveDefaultPriceWhenExists() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, POPULATOR_PRICE_AMOUNT.compareTo(result.get().getAmount()));
        Assertions.assertEquals(POPULATOR_PRICE_CURRENCY, result.get().getCurrency());
        Assertions.assertFalse(result.get().isSpecial());
    }

    @Test
    public void testFindEffectiveDefaultPriceWhenNotExists() {
        // 1. Arrange
        final Long productId = NON_EXISTENT_PRODUCT_ID;

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindEffectiveDefaultPriceWhenSpecialExistsReturnsDefault() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITH_SPECIAL_PRICE_ID;

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, DEFAULT_AMOUNT.compareTo(result.get().getAmount()));
        Assertions.assertFalse(result.get().isSpecial());
    }

    @Test
    public void testFindEffectiveDefaultPriceWhenMultipleDefaultsReturnsLatest() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_LATEST_DEFAULT_ID;

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, UPDATED_AMOUNT.compareTo(result.get().getAmount()));
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenNone() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenExpired() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITH_EXPIRED_SPECIAL_ID;

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenCurrentExists() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITH_SPECIAL_PRICE_ID;

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(0, SPECIAL_AMOUNT.compareTo(result.get(0).getAmount()));
        Assertions.assertEquals(SPECIAL_FROM, result.get(0).getPriceFrom());
        Assertions.assertEquals(SPECIAL_TO, result.get(0).getPriceTo());
        Assertions.assertTrue(result.get(0).isSpecial());
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenDuplicateRangeReturnsLatest() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_DUPLICATE_SPECIALS_ID;

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(0, SPECIAL_AMOUNT_2.compareTo(result.get(0).getAmount()));
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenMultipleDistinctRanges() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_MULTIPLE_SPECIALS_ID;

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(SPECIAL_FROM, result.get(0).getPriceFrom());
        Assertions.assertEquals(SPECIAL_FROM_2, result.get(1).getPriceFrom());
    }

    @Test
    public void testFindOverlappingPricesWhenRowsTouchRange() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_OVERLAPPING_PRICES_ID;
        final LocalDate startDate = LocalDate.of(2026, 5, 10);
        final LocalDate endDate = LocalDate.of(2026, 5, 22);

        // 2. Exercise
        final List<Price> result = priceDao.findOverlappingPrices(productId, startDate, endDate);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
    }
}
