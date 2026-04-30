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

    private static final String TEST_USER_NAME     = "[NAME]";
    private static final String TEST_USER_SURNAME  = "[SURNAME]";
    private static final String TEST_USER_EMAIL    = "email@example.com";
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
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to) VALUES (?, ?, ?, '2020-01-01', '9999-12-31')",
                productId, amount, currency.name());
    }

    private void insertExpiredPrice(final Long productId, final BigDecimal amount, final Currency currency) {
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to) VALUES (?, ?, ?, '1990-01-01', '2000-01-01')",
                productId, amount, currency.name());
    }

    // ============================ createPrice ============================

    @Test
    public void testCreatePriceWhenValidInput() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);

        // 2. Exercise
        final Price result = priceDao.createPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(productId, result.getProductId());
        Assertions.assertEquals(0, DEFAULT_AMOUNT.compareTo(result.getAmount()));
        Assertions.assertEquals(DEFAULT_CURRENCY, result.getCurrency());
        Assertions.assertEquals(LocalDate.now(), result.getPriceFrom());
        Assertions.assertEquals(LocalDate.of(9999, 12, 31), result.getPriceTo());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "prices"));
    }

    // ============================ updatePrice ============================

    @Test
    public void testUpdatePriceWhenProductHasCurrentPrice() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, DEFAULT_AMOUNT, DEFAULT_CURRENCY);

        // 2. Exercise
        priceDao.updatePrice(productId, UPDATED_AMOUNT, UPDATED_CURRENCY);

        // 3. Assert
        Assertions.assertEquals(2, JdbcTestUtils.countRowsInTable(jdbcTemplate, "prices"));
        final Optional<Price> currentPrice = priceDao.findCurrentByProductId(productId);
        Assertions.assertTrue(currentPrice.isPresent());
        Assertions.assertEquals(0, UPDATED_AMOUNT.compareTo(currentPrice.get().getAmount()));
        Assertions.assertEquals(UPDATED_CURRENCY, currentPrice.get().getCurrency());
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
}
