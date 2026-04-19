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
import java.time.LocalDate;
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

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }


    private Long insertUser() {
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                "Test", "User", "testuser@example.com", "pass");
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, "testuser@example.com");
    }

    private Long insertProduct(final Long providerId) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, "Ski Jacket", "A nice jacket", "BARILOCHE", "NEW", "M", "NorthFace", "MEN", "JACKET");
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }

    private Long insertPrice(final Long productId) {
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to) VALUES (?, ?, ?, ?, ?)",
                productId, new BigDecimal("100.00"), "USD",
                java.sql.Date.valueOf(LocalDate.of(2026, 6, 1)),
                java.sql.Date.valueOf(LocalDate.of(2026, 8, 31)));
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM prices", Long.class);
    }

    @Test
    public void testCreatePrice() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final BigDecimal amount = new BigDecimal("150.00");
        final Currency currency = Currency.USD;
        final LocalDate priceFrom = LocalDate.of(2026, 7, 1);
        final LocalDate priceTo = LocalDate.of(2026, 9, 30);

        // 2. Exercise
        final Price result = priceDao.createPrice(productId, amount, currency, priceFrom, priceTo);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(productId, result.getProductId());
        Assertions.assertEquals(0, amount.compareTo(result.getAmount()));
        Assertions.assertEquals(currency, result.getCurrency());
        Assertions.assertEquals(priceFrom, result.getPriceFrom());
        Assertions.assertEquals(priceTo, result.getPriceTo());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "prices"));
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long priceId = insertPrice(productId);

        // 2. Exercise
        final Optional<Price> result = priceDao.findById(priceId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(priceId, result.get().getId());
        Assertions.assertEquals(productId, result.get().getProductId());
        Assertions.assertEquals(Currency.USD, result.get().getCurrency());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange — tabla vacía

        // 2. Exercise
        final Optional<Price> result = priceDao.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testGetPriceAtWhenDateInRange() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertPrice(productId); // rango: 2026-06-01 a 2026-08-31

        // 2. Exercise
        final Optional<Price> result = priceDao.getPriceAt(productId, LocalDate.of(2026, 7, 15));

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(productId, result.get().getProductId());
    }

    @Test
    public void testGetPriceAtWhenDateOutOfRange() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertPrice(productId); // rango: 2026-06-01 a 2026-08-31

        // 2. Exercise
        final Optional<Price> result = priceDao.getPriceAt(productId, LocalDate.of(2026, 9, 1));

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testCloseCurrentPrice() {
        // 1. Arrange — insert a price active today (past → far future)
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final LocalDate today = LocalDate.now();
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to) VALUES (?, ?, ?, ?, ?)",
                productId, new BigDecimal("100.00"), "USD",
                java.sql.Date.valueOf(today.minusDays(10)),
                java.sql.Date.valueOf(LocalDate.of(9999, 12, 31)));

        // 2. Exercise
        priceDao.closeCurrentPrice(productId, today);

        // 3. Assert — price_to should now be today
        final Optional<Price> result = priceDao.getPriceAt(productId, today);
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(today, result.get().getPriceTo());
    }

    @Test
    public void testCloseCurrentPriceWhenNoCurrent() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);

        // 2. Exercise — no current price, should not throw
        priceDao.closeCurrentPrice(productId, LocalDate.now());

        // 3. Assert — nothing changed
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTable(jdbcTemplate, "prices"));
    }
}
