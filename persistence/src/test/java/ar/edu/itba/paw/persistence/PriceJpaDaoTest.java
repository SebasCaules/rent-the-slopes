package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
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

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class PriceJpaDaoTest {

    private static final String PRICES_TABLE = "prices";

    private static final Long POPULATOR_PRODUCT_ID = 1L;
    private static final Long NON_EXISTENT_PRODUCT_ID = 999L;
    private static final Long POPULATOR_PRODUCT_MIXED_PRICES_ID = 17L;
    private static final Long POPULATOR_PRODUCT_OVERLAPPING_PRICES_ID = 22L;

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
    private static final LocalDate POPULATOR_CURRENT_SPECIAL_FROM = LocalDate.of(2026, 1, 1);
    private static final LocalDate POPULATOR_CURRENT_SPECIAL_TO = LocalDate.of(2099, 12, 31);

    private static final BigDecimal POPULATOR_DEFAULT_AMOUNT = BigDecimal.valueOf(50);
    private static final BigDecimal POPULATOR_CURRENT_SPECIAL_AMOUNT = BigDecimal.valueOf(80);
    private static final LocalDate DATE_INSIDE_CURRENT_SPECIAL = LocalDate.of(2026, 6, 15);
    private static final LocalDate DATE_OUTSIDE_CURRENT_SPECIAL = LocalDate.of(2025, 6, 15);

    @Autowired
    private PriceDao priceDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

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

    private Product productRef(final Long productId) {
        return em.getReference(Product.class, productId);
    }

    private void assertPriceEquals(final Price expected, final Price actual) {
        Assertions.assertEquals(expected.getProductId(), actual.getProductId());
        Assertions.assertEquals(0, expected.getAmount().compareTo(actual.getAmount()));
        Assertions.assertEquals(expected.getCurrency(), actual.getCurrency());
        Assertions.assertEquals(expected.getPriceFrom(), actual.getPriceFrom());
        Assertions.assertEquals(expected.getPriceTo(), actual.getPriceTo());
        Assertions.assertEquals(expected.isSpecial(), actual.isSpecial());
    }

    private void assertPriceListEquals(final List<Price> expected, final List<Price> actual) {
        Assertions.assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) {
            assertPriceEquals(expected.get(i), actual.get(i));
        }
    }

    @Test
    public void testCreatePriceWhenDefaultRangeReturnsDefaultPrice() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final LocalDate priceTo = null;

        // 2. Exercise
        final Price result = priceDao.createPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY, DEFAULT_FROM, priceTo);
        em.flush();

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
        em.flush();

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
    public void testFindAllCurrentPricesWhenDefaultAndNonExpiredSpecialsExistReturnsAllCurrentPrices() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_MIXED_PRICES_ID;
        final Product product = productRef(productId);
        final List<Price> expectedPrices = List.of(
                new Price(product, BigDecimal.valueOf(50), Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null),
                new Price(product, BigDecimal.valueOf(80), Currency.ARS,
                        POPULATOR_SPECIAL_FROM, POPULATOR_SPECIAL_TO)
        );

        // 2. Exercise
        final List<Price> result = priceDao.findAllCurrentPrices(productId);

        // 3. Assert
        assertPriceListEquals(expectedPrices, result);
    }

    @Test
    public void testFindOverlappingPricesWhenRowsTouchRangeReturnsListOfPrices() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_OVERLAPPING_PRICES_ID;
        final Product product = productRef(productId);
        final LocalDate startDate = LocalDate.of(2026, 5, 10);
        final LocalDate endDate = LocalDate.of(2026, 5, 22);
        final List<Price> expectedPrices = List.of(
                new Price(product, BigDecimal.valueOf(50), Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null),
                new Price(product, BigDecimal.valueOf(80), Currency.ARS,
                        POPULATOR_CURRENT_SPECIAL_FROM, POPULATOR_CURRENT_SPECIAL_TO)
        );

        // 2. Exercise
        final List<Price> result = priceDao.findOverlappingPrices(productId, startDate, endDate);

        // 3. Assert
        assertPriceListEquals(expectedPrices, result);
    }

    @Test
    public void testFindOverlappingPricesByProductIdsWhenSomeOverlapReturnsGroupedMap() {
        // 1. Arrange — product 17 has only the default overlapping; product 22 has default + current special.
        final Long productId17 = POPULATOR_PRODUCT_MIXED_PRICES_ID;
        final Long productId22 = POPULATOR_PRODUCT_OVERLAPPING_PRICES_ID;
        final Collection<Long> productIds = List.of(productId17, productId22);
        final LocalDate startDate = LocalDate.of(2026, 5, 15);
        final LocalDate endDate = LocalDate.of(2026, 5, 20);
        final Product product17 = productRef(productId17);
        final Product product22 = productRef(productId22);
        final List<Price> expectedFor17 = List.of(
                new Price(product17, BigDecimal.valueOf(50), Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null)
        );
        final List<Price> expectedFor22 = List.of(
                new Price(product22, BigDecimal.valueOf(50), Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null),
                new Price(product22, BigDecimal.valueOf(80), Currency.ARS,
                        POPULATOR_CURRENT_SPECIAL_FROM, POPULATOR_CURRENT_SPECIAL_TO)
        );

        // 2. Exercise
        final Map<Long, List<Price>> result = priceDao.findOverlappingPricesByProductIds(
                productIds, startDate, endDate);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        assertPriceListEquals(expectedFor17, result.get(productId17));
        assertPriceListEquals(expectedFor22, result.get(productId22));
    }

    @Test
    public void testFindOverlappingPricesByProductIdsWhenNoneExistReturnsEmptyMap() {
        // 1. Arrange
        final Collection<Long> productIds = List.of(NON_EXISTENT_PRODUCT_ID);
        final LocalDate startDate = LocalDate.of(2026, 5, 15);
        final LocalDate endDate = LocalDate.of(2026, 5, 20);

        // 2. Exercise
        final Map<Long, List<Price>> result = priceDao.findOverlappingPricesByProductIds(
                productIds, startDate, endDate);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindEffectiveByProductIdsWhenDateInsideSpecialRangeReturnsSpecial() {
        // 1. Arrange — product 22 has default (50, priceTo=NULL) + special (80, 2026-01-01..2099-12-31).
        final Long productId = POPULATOR_PRODUCT_OVERLAPPING_PRICES_ID;
        final Product product = productRef(productId);
        final LocalDate at = DATE_INSIDE_CURRENT_SPECIAL;
        final List<Price> expected = List.of(
                new Price(product, POPULATOR_CURRENT_SPECIAL_AMOUNT, Currency.ARS,
                        POPULATOR_CURRENT_SPECIAL_FROM, POPULATOR_CURRENT_SPECIAL_TO)
        );

        // 2. Exercise
        final List<Price> result = priceDao.findEffectiveByProductIds(List.of(productId), at);

        // 3. Assert — the special wins over the default for a date inside its range.
        assertPriceListEquals(expected, result);
    }

    @Test
    public void testFindEffectiveByProductIdsWhenDateOutsideSpecialRangeReturnsDefault() {
        // 1. Arrange — same product 22; the queried date is before the special's price_from,
        // so only the default (priceTo=NULL) covers it.
        final Long productId = POPULATOR_PRODUCT_OVERLAPPING_PRICES_ID;
        final Product product = productRef(productId);
        final LocalDate at = DATE_OUTSIDE_CURRENT_SPECIAL;
        final List<Price> expected = List.of(
                new Price(product, POPULATOR_DEFAULT_AMOUNT, Currency.ARS,
                        POPULATOR_DEFAULT_FROM, null)
        );

        // 2. Exercise
        final List<Price> result = priceDao.findEffectiveByProductIds(List.of(productId), at);

        // 3. Assert — outside the special range the default is returned, not the special.
        assertPriceListEquals(expected, result);
    }
}
