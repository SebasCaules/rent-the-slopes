package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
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
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class PriceJdbcDaoTest {

    @Autowired
    private PriceDao priceDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    private static final BigDecimal DEFAULT_AMOUNT   = BigDecimal.valueOf(50);
    private static final BigDecimal UPDATED_AMOUNT   = BigDecimal.valueOf(100);
    private static final Currency   DEFAULT_CURRENCY = Currency.ARS;
    private static final Currency   UPDATED_CURRENCY = Currency.USD;

    private static final LocalDate DEFAULT_FROM = LocalDate.of(2020, 1, 1);

    private static final BigDecimal SPECIAL_AMOUNT  = BigDecimal.valueOf(80);
    private static final BigDecimal SPECIAL_AMOUNT2 = BigDecimal.valueOf(120);
    private static final LocalDate  SPECIAL_FROM    = LocalDate.of(2030, 1, 10);
    private static final LocalDate  SPECIAL_TO      = LocalDate.of(2030, 1, 20);
    private static final LocalDate  SPECIAL_FROM2   = LocalDate.of(2030, 2, 1);
    private static final LocalDate  SPECIAL_TO2     = LocalDate.of(2030, 2, 10);

    private static final String TEST_USER_NAME     = "[NAME]";
    private static final String TEST_USER_SURNAME  = "[SURNAME]";
    private static final String TEST_USER_EMAIL    = "[EMAIL]@example.com";
    private static final String TEST_USER_PASSWORD = "[PASSWORD]";
    private static final String TEST_PRODUCT_TITLE = "[TITLE]";
    private static final String TEST_PRODUCT_DESC  = "[DESCRIPTION]";
    private static final String TEST_BRAND         = "[BRAND]";

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    // ============================ HELPER METHODS ============================

    private Long insertUser() {
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                TEST_USER_NAME, TEST_USER_SURNAME, TEST_USER_EMAIL, TEST_USER_PASSWORD);
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, TEST_USER_EMAIL);
    }

    private Long insertProduct(final Long providerId) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, TEST_PRODUCT_TITLE, TEST_PRODUCT_DESC,
                Location.BARILOCHE.name(), Condition.NEW.name(), Size.M.name(),
                TEST_BRAND, Gender.MEN.name(), Category.JACKET.name(), ProductStatus.ACTIVE.name());
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }

    private void insertCurrentPrice(final Long productId, final BigDecimal amount, final Currency currency) {
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to) VALUES (?, ?, ?, '2020-01-01', NULL)",
                productId, amount, currency.name());
    }

    private void insertExpiredPrice(final Long productId, final BigDecimal amount, final Currency currency) {
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to) VALUES (?, ?, ?, '1990-01-01', '2000-01-01')",
                productId, amount, currency.name());
    }

    // ============================ createPrice ============================

    @Test
    public void testCreatePriceWhenDefaultRange() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);

        // 2. Exercise
        final Price result = priceDao.createPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY, DEFAULT_FROM, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(productId, result.getProductId());
        Assertions.assertEquals(0, DEFAULT_AMOUNT.compareTo(result.getAmount()));
        Assertions.assertEquals(DEFAULT_CURRENCY, result.getCurrency());
        Assertions.assertEquals(DEFAULT_FROM, result.getPriceFrom());
        Assertions.assertNull(result.getPriceTo());
        Assertions.assertFalse(result.isSpecial());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "prices"));
    }

    @Test
    public void testCreatePriceWhenSpecialRange() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final LocalDate specialFrom = LocalDate.of(2026, 5, 15);
        final LocalDate specialTo   = LocalDate.of(2026, 5, 20);

        // 2. Exercise
        final Price result = priceDao.createPrice(productId, UPDATED_AMOUNT, DEFAULT_CURRENCY, specialFrom, specialTo);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(specialFrom, result.getPriceFrom());
        Assertions.assertEquals(specialTo, result.getPriceTo());
        Assertions.assertTrue(result.isSpecial());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "prices"));
    }

    // ============================ findAllCurrentPrices ============================

    @Test
    public void testFindAllCurrentPricesReturnsDefaultAndNonExpiredSpecials() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY);
        // Special price in the future
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to) VALUES (?, ?, ?, '2099-01-01', '2099-12-31')",
                productId, UPDATED_AMOUNT, DEFAULT_CURRENCY.name());
        // Expired price — should not appear
        insertExpiredPrice(productId, UPDATED_AMOUNT, DEFAULT_CURRENCY);

        // 2. Exercise
        final List<Price> result = priceDao.findAllCurrentPrices(productId);

        // 3. Assert — default + future special, not the expired one
        Assertions.assertEquals(2, result.size());
    }

    // ============================ findByProductId ============================

    @Test
    public void testFindByProductIdWhenProductHasPrices() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertExpiredPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY);
        insertCurrentPrice(productId, UPDATED_AMOUNT, UPDATED_CURRENCY);

        // 2. Exercise
        final List<Price> result = priceDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(LocalDate.of(1990, 1, 1), result.get(0).getPriceFrom());
        Assertions.assertEquals(LocalDate.of(2020, 1, 1), result.get(1).getPriceFrom());
    }

    @Test
    public void testFindByProductIdWhenProductHasNoPrice() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);

        // 2. Exercise
        final List<Price> result = priceDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByProductIdWhenMultipleProductsExist() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId1 = insertProduct(userId);
        final Long productId2 = insertProduct(userId);
        insertCurrentPrice(productId1, DEFAULT_AMOUNT, DEFAULT_CURRENCY);
        insertCurrentPrice(productId2, UPDATED_AMOUNT, UPDATED_CURRENCY);

        // 2. Exercise
        final List<Price> result = priceDao.findByProductId(productId1);

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(productId1, result.get(0).getProductId());
    }

    // ============================ findCurrentByProductId ============================

    @Test
    public void testFindCurrentByProductIdWhenCurrentPriceExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY);

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(productId, result.get().getProductId());
        Assertions.assertEquals(0, DEFAULT_AMOUNT.compareTo(result.get().getAmount()));
        Assertions.assertEquals(DEFAULT_CURRENCY, result.get().getCurrency());
    }

    @Test
    public void testFindCurrentByProductIdWhenOverlappingRowsReturnsMostRecentInsertedAt() {
        // 1. Arrange: two default prices with different inserted_at — the newer one wins
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to, inserted_at) VALUES (?, ?, ?, '2020-01-01', NULL, '2024-01-01 00:00:00')",
                productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY.name());
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to, inserted_at) VALUES (?, ?, ?, '2020-01-01', NULL, '2025-01-01 00:00:00')",
                productId, UPDATED_AMOUNT, DEFAULT_CURRENCY.name());

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert — most recently inserted wins
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, UPDATED_AMOUNT.compareTo(result.get().getAmount()));
    }

    @Test
    public void testFindCurrentByProductIdWhenSpecialAndDefaultOverlapThenReturnsSpecial() {
        // 1. Arrange: both rows have identical inserted_at — special must win via (price_to IS NOT NULL) DESC
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to, inserted_at) VALUES (?, ?, ?, '2020-01-01', NULL, '2025-01-01 00:00:00')",
                productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY.name());
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to, inserted_at) VALUES (?, ?, ?, '2025-01-01', '2099-12-31', '2025-01-01 00:00:00')",
                productId, SPECIAL_AMOUNT, DEFAULT_CURRENCY.name());

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert — special wins even with identical inserted_at
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, SPECIAL_AMOUNT.compareTo(result.get().getAmount()));
        Assertions.assertTrue(result.get().isSpecial());
    }

    @Test
    public void testFindCurrentByProductIdWhenNoPriceExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindCurrentByProductIdWhenPriceIsExpired() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertExpiredPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY);

        // 2. Exercise
        final Optional<Price> result = priceDao.findCurrentByProductId(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // ============================ findCurrentByProductIds ============================

    @Test
    public void testFindCurrentByProductIdsWhenMultipleProductsExist() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId1 = insertProduct(userId);
        final Long productId2 = insertProduct(userId);
        insertCurrentPrice(productId1, DEFAULT_AMOUNT, DEFAULT_CURRENCY);
        insertCurrentPrice(productId2, UPDATED_AMOUNT, UPDATED_CURRENCY);

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(List.of(productId1, productId2));

        // 3. Assert
        Assertions.assertEquals(2, result.size());
    }

    @Test
    public void testFindCurrentByProductIdsWhenOnlySubsetHasCurrentPrice() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId1 = insertProduct(userId);
        final Long productId2 = insertProduct(userId);
        insertCurrentPrice(productId1, DEFAULT_AMOUNT, DEFAULT_CURRENCY);

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(List.of(productId1, productId2));

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(productId1, result.get(0).getProductId());
    }

    @Test
    public void testFindCurrentByProductIdsWhenEmptyCollection() {
        // 1. Arrange
        // (empty collection — no setup needed)

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(Collections.emptyList());

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindCurrentByProductIdsWhenNullCollection() {
        // 1. Arrange
        // (null collection — no setup needed)

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindCurrentByProductIdsWhenNoneMatch() {
        // 1. Arrange
        final Long nonExistentProductId = -1L;

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentByProductIds(List.of(nonExistentProductId));

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // ============================ findEffectiveDefaultPrice ============================

    @Test
    public void testFindEffectiveDefaultPriceWhenExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY);

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, DEFAULT_AMOUNT.compareTo(result.get().getAmount()));
        Assertions.assertEquals(DEFAULT_CURRENCY, result.get().getCurrency());
        Assertions.assertFalse(result.get().isSpecial());
    }

    @Test
    public void testFindEffectiveDefaultPriceWhenNoPrices() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindEffectiveDefaultPriceWhenOnlySpecialExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        priceDao.createPrice(productId, SPECIAL_AMOUNT, DEFAULT_CURRENCY, SPECIAL_FROM, SPECIAL_TO);

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindEffectiveDefaultPriceReturnsLatest() {
        // 1. Arrange: two default prices (price_to NULL) with different inserted_at
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to, inserted_at) " +
                "VALUES (?, ?, ?, '2020-01-01', NULL, '2025-01-01 00:00:00')",
                productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY.name());
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to, inserted_at) " +
                "VALUES (?, ?, ?, '2020-01-01', NULL, '2025-06-01 00:00:00')",
                productId, UPDATED_AMOUNT, DEFAULT_CURRENCY.name());

        // 2. Exercise
        final Optional<Price> result = priceDao.findEffectiveDefaultPrice(productId);

        // 3. Assert — most recently inserted default wins
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, UPDATED_AMOUNT.compareTo(result.get().getAmount()));
    }

    // ============================ findCurrentEffectiveSpecialPrices ============================

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenNone() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY);

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenExpired() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        priceDao.createPrice(productId, SPECIAL_AMOUNT, DEFAULT_CURRENCY,
                LocalDate.of(1990, 1, 1), LocalDate.of(2000, 1, 1));

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesWhenCurrentExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        priceDao.createPrice(productId, SPECIAL_AMOUNT, DEFAULT_CURRENCY, SPECIAL_FROM, SPECIAL_TO);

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
    public void testFindCurrentEffectiveSpecialPricesDeduplicatesSameRange() {
        // 1. Arrange: two rows for the same date range — the most recently inserted wins
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to, inserted_at) " +
                "VALUES (?, ?, ?, '2030-01-10', '2030-01-20', '2025-01-01 00:00:00')",
                productId, SPECIAL_AMOUNT, DEFAULT_CURRENCY.name());
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to, inserted_at) " +
                "VALUES (?, ?, ?, '2030-01-10', '2030-01-20', '2025-06-01 00:00:00')",
                productId, SPECIAL_AMOUNT2, DEFAULT_CURRENCY.name());

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert — only the most recently inserted row for the same range wins
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(0, SPECIAL_AMOUNT2.compareTo(result.get(0).getAmount()));
    }

    @Test
    public void testFindCurrentEffectiveSpecialPricesReturnsMultipleDistinctRanges() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        priceDao.createPrice(productId, SPECIAL_AMOUNT,  DEFAULT_CURRENCY, SPECIAL_FROM,  SPECIAL_TO);
        priceDao.createPrice(productId, SPECIAL_AMOUNT2, DEFAULT_CURRENCY, SPECIAL_FROM2, SPECIAL_TO2);

        // 2. Exercise
        final List<Price> result = priceDao.findCurrentEffectiveSpecialPrices(productId);

        // 3. Assert — both ranges returned, ordered by price_from ASC
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(SPECIAL_FROM,  result.get(0).getPriceFrom());
        Assertions.assertEquals(SPECIAL_FROM2, result.get(1).getPriceFrom());
    }

    // ============================ findOverlappingPrices ============================

    @Test
    public void testFindOverlappingPricesReturnsAllRowsTouchingRange() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY);
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to) VALUES (?, ?, ?, '2026-05-15', '2026-05-20')",
                productId, UPDATED_AMOUNT, DEFAULT_CURRENCY.name());

        // 2. Exercise — range overlaps with both rows
        final List<Price> result = priceDao.findOverlappingPrices(
                productId, LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 22));

        // 3. Assert
        Assertions.assertEquals(2, result.size());
    }
}
